package com.nammagamingtamil.droidlab.feature.systemlab

import android.opengl.EGL14.*
import android.opengl.EGLConfig
import android.opengl.GLES20

/** Reads the renderer of a short-lived OpenGL ES context on the calling worker thread. */
internal fun gpuRenderer(): String? = runCatching {
    val display = eglGetDisplay(EGL_DEFAULT_DISPLAY)
    if (display == EGL_NO_DISPLAY || !eglInitialize(display, IntArray(1), 0, IntArray(1), 0)) return null
    try {
        val configs = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        val attrs = intArrayOf(EGL_SURFACE_TYPE, EGL_PBUFFER_BIT, EGL_RENDERABLE_TYPE, EGL_OPENGL_ES2_BIT, EGL_NONE)
        if (!eglChooseConfig(display, attrs, 0, configs, 0, 1, count, 0) || count[0] == 0) return null
        val cfg = configs[0] ?: return null
        val ctx = eglCreateContext(display, cfg, EGL_NO_CONTEXT,
            intArrayOf(EGL_CONTEXT_CLIENT_VERSION, 2, EGL_NONE), 0)
        if (ctx == EGL_NO_CONTEXT) return null
        try {
            val surface = eglCreatePbufferSurface(display, cfg, intArrayOf(EGL_WIDTH, 1, EGL_HEIGHT, 1, EGL_NONE), 0)
            if (surface == EGL_NO_SURFACE) return null
            try {
                if (eglMakeCurrent(display, surface, surface, ctx)) GLES20.glGetString(GLES20.GL_RENDERER) else null
            } finally {
                eglMakeCurrent(display, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT)
                eglDestroySurface(display, surface)
            }
        } finally {
            eglDestroyContext(display, ctx)
        }
    } finally {
        eglTerminate(display)
        eglReleaseThread()
    }
}.getOrNull()
