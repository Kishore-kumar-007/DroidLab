package com.nammagamingtamil.droidlab.feature.audioscope

import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.delay

/** One verified device and one command queue. Only observed state is published. */
internal class AudioControlSession(
    packets: ReceiveChannel<AudioPacket>,
    send: suspend (AudioPacket) -> Unit,
    private val settingChanged: (Map<AudioControl, Int>) -> Unit,
    private val batteryChanged: (Map<AudioPart, AudioBatteryReading?>) -> Unit,
    private val firmwareChanged: (String) -> Unit = {},
    private val codecChanged: (AudioCodec?, Set<AudioCodec>) -> Unit = { _, _ -> },
) {
    private val exchange = AudioExchange(packets, send, ::observe)
    private var capabilities: AudioCapabilities? = null
    private var identified = false
    private val settings = mutableMapOf<AudioControl, Int>()
    private val revisions = mutableMapOf<AudioControl, Long>()
    private var offeredCodecs = emptySet<AudioCodec>()
    private var reportedCodec: AudioCodec? = null

    // Upstream only trusts 0x0114 on models that answer the codec-list query.
    private fun trustedCodec(): AudioCodec? = reportedCodec?.takeIf {
        it in offeredCodecs || (it == AudioCodec.LHDC && AudioCodec.LHDC_V5 in offeredCodecs)
    }

    private fun publishCodecs() = codecChanged(trustedCodec(), offeredCodecs)

    suspend fun synchronize() {
        delay(300)
        val greeting = exchange.request(AudioProtocol.handshake(exchange.sequence()), 4000)
            ?: throw AudioHandshakeTimeout()
        val caps = (AudioProtocol.decode(greeting) as? AudioUpdate.Bitmap)?.capabilities
            ?: throw UnsupportedAudioDevice()
        delay(200)
        val identity = exchange.request(AudioProtocol.identify(exchange.sequence()), 3000)
            ?: throw AudioHandshakeTimeout()
        val product = AudioProtocol.decode(identity) as? AudioUpdate.Product ?: throw UnsupportedAudioDevice()
        if (product.id != AudioProtocol.MODEL_ID) throw UnsupportedAudioDevice()
        capabilities = caps
        identified = true
        if (caps.supports(0x0200)) {
            val offered = exchange.request(AudioProtocol.offeredEvents(exchange.sequence()))?.let(AudioProtocol::decode)
                as? AudioUpdate.OfferedEvents
            for (sub in AudioProtocol.subscriptions(1, caps, offered?.codes)) {
                delay(200)
                exchange.request(sub.copy(sequence = exchange.sequence()), 700)
            }
        }
        refresh()
    }

    suspend fun refresh() {
        val caps = capabilities ?: return
        val reads = AudioProtocol.reads(1, caps)
        for (read in reads) {
            delay(200)
            exchange.request(read.copy(sequence = exchange.sequence()), 750)
        }
    }

    private suspend fun refreshNegotiatedCodec(caps: AudioCapabilities) {
        if (!caps.supports(0x0114) || offeredCodecs.isEmpty()) return
        reportedCodec = null
        publishCodecs()
        exchange.request(AudioProtocol.codecRead(exchange.sequence()), 750)
    }

    fun observe(packet: AudioPacket) {
        if (!identified) return
        val caps = capabilities ?: return
        val updated = when (val event = AudioProtocol.decode(packet, caps)) {
            is AudioUpdate.ReportedCodec -> {
                reportedCodec = event.codec
                publishCodecs()
                false
            }
            is AudioUpdate.OfferedCodecs -> {
                offeredCodecs = event.codecs
                publishCodecs()
                false
            }
            is AudioUpdate.Firmware -> {
                firmwareChanged(event.version)
                false
            }
            is AudioUpdate.Gestures -> {
                for (control in AudioControl.entries) {
                    val part = control.part ?: continue
                    val tap = control.tapGesture ?: continue
                    val choice = if (event.table.hasSlot(part, tap)) event.table.value(part, tap) else null
                    observed(control, choice?.let(tap.choices::indexOf)?.takeIf { it >= 0 })
                }
                true
            }
            is AudioUpdate.Battery -> {
                batteryChanged(event.levels)
                false
            }
            is AudioUpdate.Noise -> if (caps.noise) {
                val mode = event.mode
                observed(AudioControl.Noise, when (mode) {
                    AudioNoise.NORMAL -> 0
                    AudioNoise.TRANSPARENCY -> 1
                    null -> null
                    else -> 2
                })
                observed(AudioControl.AncStrength, when (mode) {
                    AudioNoise.LIGHT -> 0
                    AudioNoise.MEDIUM -> 1
                    AudioNoise.DEEP -> 2
                    AudioNoise.SMART -> 3
                    else -> null
                })
                true
            } else false
            is AudioUpdate.Equalizer -> if (caps.equalizer) {
                observed(AudioControl.Equalizer, event.preset?.let(presets::indexOf)?.takeIf { it >= 0 })
                true
            } else false
            is AudioUpdate.Switches -> {
                for ((control, toggle) in toggles) {
                    if (caps.switches) event.values[toggle]?.let { observed(control, if (it) 1 else 0) }
                }
                true
            }
            else -> false
        }
        if (updated) settingChanged(settings.toMap())
    }

    private fun observed(control: AudioControl, value: Int?) {
        revisions[control] = revision(control) + 1
        if (value == null) settings.remove(control) else settings[control] = value
    }

    private fun revision(control: AudioControl): Long = revisions[control] ?: 0

    suspend fun change(control: AudioControl, value: Int): AudioError? {
        if (control !in settings || value !in control.range()) return AudioError.Unconfirmed
        val caps = capabilities ?: return AudioError.Unconfirmed
        if (control == AudioControl.HighQuality && value == 1) {
            // Observe the link again before applying the same codec guard QuickBuds uses.
            refreshNegotiatedCodec(caps)
            if (trustedCodec()?.allowsHighQuality == false) return AudioError.Rejected
        }
        val tap = control.tapGesture
        val gestureTable = if (tap == null) null else {
            val reported = exchange.request(AudioProtocol.gestureRead(exchange.sequence())) ?: return AudioError.Timeout
            (AudioProtocol.decode(reported, caps) as? AudioUpdate.Gestures)?.table ?: return AudioError.Unconfirmed
        }
        val seq = exchange.sequence()
        val request = when (control) {
            AudioControl.Noise -> AudioProtocol.noiseWrite(seq, noiseModes[value])
            AudioControl.AncStrength -> AudioProtocol.noiseWrite(seq, strengths[value])
            AudioControl.Equalizer -> AudioProtocol.eqWrite(seq, presets[value])
            else -> if (tap == null) AudioProtocol.switchWrite(seq, toggles.getValue(control), value == 1, caps)
            else {
                val table = gestureTable ?: return AudioError.Unconfirmed
                val part = control.part ?: return AudioError.Unconfirmed
                AudioProtocol.gestureWrite(seq, table, part, tap, tap.choices[value]) ?: return AudioError.Unconfirmed
            }
        }
        if (!caps.supports(request.command)) return AudioError.Unconfirmed

        val version = revision(control)
        val response = exchange.request(request, 2000)
        val result = response?.let { AudioProtocol.decode(it, caps) } as? AudioUpdate.WriteResult
        if (result?.status != null && result.status != 0) return AudioError.Rejected

        val affectsAudioLink = control in setOf(AudioControl.HighQuality, AudioControl.Gaming,
            AudioControl.Dual, AudioControl.Spatial)
        val read = when (control) {
            AudioControl.Noise, AudioControl.AncStrength -> AudioProtocol::noiseRead
            AudioControl.Equalizer -> AudioProtocol::eqRead
            else -> if (tap != null) AudioProtocol::gestureRead
            else if (affectsAudioLink) { s: Int -> AudioProtocol.switchRead(s, caps = caps) }
            else { s: Int -> AudioProtocol.switchRead(s, toggles.getValue(control), caps) }
        }
        repeat(3) {
            // Low latency can take around a second to apply after the ACK.
            delay(if (control == AudioControl.Gaming) 400 else 200)
            exchange.request(read(exchange.sequence()), 600)
            if (revision(control) > version && settings[control] == value) {
                if (affectsAudioLink) refreshNegotiatedCodec(caps)
                return null
            }
        }
        if (revision(control) == version) {
            settings.remove(control)
            settingChanged(settings.toMap())
        }
        return if (response == null) AudioError.Timeout else AudioError.Unconfirmed
    }

    private companion object {
        val noiseModes = listOf(AudioNoise.NORMAL, AudioNoise.TRANSPARENCY, AudioNoise.ANC)
        val strengths = listOf(AudioNoise.LIGHT, AudioNoise.MEDIUM, AudioNoise.DEEP, AudioNoise.SMART)
        val presets = listOf(AudioPreset.NATURAL, AudioPreset.BASS_BOOST, AudioPreset.CLEAR_VOCALS, AudioPreset.CLEAR_BASS)
        val toggles = mapOf(
            AudioControl.Gaming to AudioToggle.GAME,
            AudioControl.Spatial to AudioToggle.SPATIAL,
            AudioControl.Dual to AudioToggle.DUAL,
            AudioControl.Wear to AudioToggle.WEAR,
            AudioControl.Wind to AudioToggle.WIND,
            AudioControl.Voice to AudioToggle.VOICE,
            AudioControl.HighQuality to AudioToggle.HI_RES,
        )
    }
}
