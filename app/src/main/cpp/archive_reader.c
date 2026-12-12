#include <archive.h>
#include <archive_entry.h>
#include <jni.h>
#include <stdint.h>
#include <stdlib.h>
#include <stdio.h>
#include <string.h>
#include <errno.h>
#include <limits.h>
#include <zlib.h>

#define API(name) Java_com_nammagamingtamil_droidlab_feature_filelab_NativeReadSession_##name
#define PACKAGE "com/nammagamingtamil/droidlab/feature/filelab/"
#define BUFFER_SIZE (64 * 1024)
#define HEADER_BUDGET (32LL * 1024 * 1024)

// Limit total allocation requests from statically linked decoder code per pass. This
// conservative budget also bounds archives that repeatedly allocate and release buffers.
typedef struct {
    struct archive *archive;
    struct archive_entry *entry;
    FILE *input;
    gzFile gzip;
    int64_t input_seen;
    JNIEnv *env;
    jobject session;
    jmethodID checkpoint;
    size_t alloc_left;
    int exhausted;
    int64_t decoded_limit;
    unsigned char input_buf[BUFFER_SIZE];
    unsigned char output_buf[BUFFER_SIZE];
} Reader;

static _Thread_local Reader *active;
static int charge(size_t n) {
    if (!active) return 1;
    if (n <= active->alloc_left) {
        active->alloc_left -= n;
        return 1;
    }
    active->exhausted = 1;
    errno = ENOMEM;
    return 0;
}

void *__real_malloc(size_t);
void *__real_calloc(size_t, size_t);
void *__real_realloc(void *, size_t);
char *__real_strdup(const char *);
char *__real_strndup(const char *, size_t);
void *__wrap_malloc(size_t n) { return charge(n) ? __real_malloc(n) : NULL; }
void *__wrap_calloc(size_t n, size_t size) {
    if (size && n > SIZE_MAX / size) return NULL;
    return charge(n * size) ? __real_calloc(n, size) : NULL;
}
void *__wrap_realloc(void *p, size_t size) { return charge(size) ? __real_realloc(p, size) : NULL; }
char *__wrap_strdup(const char *s) { return charge(strlen(s) + 1) ? __real_strdup(s) : NULL; }
char *__wrap_strndup(const char *s, size_t n) {
    return charge(strnlen(s, n) + 1) ? __real_strndup(s, n) : NULL;
}

static void fail(JNIEnv *env, const char *type) {
    if ((*env)->ExceptionCheck(env)) return;
    jclass cls = (*env)->FindClass(env, type);
    if (!cls) return;
    jmethodID init = (*env)->GetMethodID(env, cls, "<init>", "()V");
    if (!init) return;
    jobject exception = (*env)->NewObject(env, cls, init);
    if (exception) (*env)->Throw(env, exception);
}

static void decoder_error(JNIEnv *env, Reader *r) {
    if (r->exhausted) fail(env, PACKAGE "LimitExceeded");
    else if (r->archive && archive_read_has_encrypted_entries(r->archive) > 0)
        fail(env, PACKAGE "UnsupportedArchive");
    else fail(env, PACKAGE "InvalidArchive");
}

static la_ssize_t read_input(struct archive *a, void *opaque, const void **buf) {
    Reader *r = opaque;
    (void)a;
    if (r->input_seen > r->decoded_limit) {
        r->exhausted = 1;
        return -1;
    }
    JNIEnv *env = r->env;
    if ((*env)->ExceptionCheck(env)) return -1;
    (*env)->CallVoidMethod(env, r->session, r->checkpoint);
    if ((*env)->ExceptionCheck(env)) return -1;
    *buf = r->input_buf;
    int size;
    if (r->gzip) {
        size = gzread(r->gzip, r->input_buf, sizeof(r->input_buf));
        int err;
        gzerror(r->gzip, &err);
        if (size < 0 || (err != Z_OK && err != Z_STREAM_END)) return -1;
    } else {
        size = (int)fread(r->input_buf, 1, sizeof(r->input_buf), r->input);
        if (ferror(r->input)) return -1;
    }
    r->input_seen += size;
    if (r->input_seen > r->decoded_limit) {
        r->exhausted = 1;
        return -1;
    }
    return size;
}

static void dispose(Reader *r) {
    if (r->archive) archive_read_free(r->archive);
    if (r->input) fclose(r->input);
    if (r->gzip) gzclose(r->gzip);
    if (r->session) (*r->env)->DeleteGlobalRef(r->env, r->session);
    active = NULL;
    free(r);
}

JNIEXPORT jlong JNICALL API(open)(JNIEnv *env, jobject self, jbyteArray encoded, jlong expanded, jint kind) {
    Reader *r = calloc(1, sizeof(*r));
    if (!r) { fail(env, PACKAGE "LimitExceeded"); return 0; }
    r->env = env;
    r->session = (*env)->NewGlobalRef(env, self);
    jclass cls = (*env)->GetObjectClass(env, self);
    r->checkpoint = cls ? (*env)->GetMethodID(env, cls, "checkpoint", "()V") : NULL;
    r->alloc_left = 192U * 1024 * 1024;
    r->decoded_limit = kind == 1 || kind == 2 ? expanded + HEADER_BUDGET : INT64_MAX;
    jsize n = (*env)->GetArrayLength(env, encoded);
    char path[PATH_MAX];
    if (!r->checkpoint || !r->session || n <= 0 || n >= (jsize)sizeof(path)) goto invalid;
    (*env)->GetByteArrayRegion(env, encoded, 0, n, (jbyte *)path);
    if ((*env)->ExceptionCheck(env)) goto invalid;
    path[n] = 0;
    if (kind == 2) r->gzip = gzopen(path, "rb");
    else r->input = fopen(path, "rb");
    active = r;
    if ((!r->input && !r->gzip) || !(r->archive = archive_read_new())) goto invalid;
    // Only the exact decoder requested by the signature detector can bid.
    int support;
    switch (kind) {
        case 4: support = archive_read_support_format_rar(r->archive); break;
        case 5: support = archive_read_support_format_rar5(r->archive); break;
        case 1:
        case 2: support = archive_read_support_format_tar(r->archive); break;
        default: goto invalid;
    }
    if (support != ARCHIVE_OK || archive_read_open(r->archive, r, NULL, read_input, NULL) != ARCHIVE_OK) goto invalid;
    active = NULL;
    return (jlong)(intptr_t)r;
invalid:
    // A failed open has no selected reader. Format-specific state may only
    // be queried after archive_read_open succeeds.
    fail(env, r->exhausted ? PACKAGE "LimitExceeded" : PACKAGE "InvalidArchive");
    dispose(r);
    return 0;
}

JNIEXPORT jbyteArray JNICALL API(next)(JNIEnv *env, jobject self, jlong handle) {
    (void)self;
    Reader *r = (Reader *)(intptr_t)handle;
    active = r;
    int status = archive_read_next_header(r->archive, &r->entry);
    if (status == ARCHIVE_EOF && !r->exhausted) {
        // The TAR reader stops at its end markers. Consume the gzip trailer so
        // truncated streams and checksum failures are reported before success.
        if (r->gzip) {
            const void *ignored;
            la_ssize_t n;
            do { n = read_input(r->archive, r, &ignored); } while (n > 0);
            if (n < 0) goto invalid;
        }
        active = NULL;
        return NULL;
    }
    if (status != ARCHIVE_OK || r->exhausted) goto invalid;
    mode_t type = archive_entry_filetype(r->entry);
    if ((type != AE_IFREG && type != AE_IFDIR) || archive_entry_hardlink(r->entry) ||
        archive_entry_symlink(r->entry) || archive_entry_is_encrypted(r->entry) ||
        archive_entry_sparse_count(r->entry) != 0) {
        active = NULL;
        fail(env, PACKAGE "UnsupportedArchive");
        return NULL;
    }
    if (!archive_entry_size_is_set(r->entry)) goto invalid;
    const char *name = archive_entry_pathname_utf8(r->entry);
    if (!name) name = archive_entry_pathname(r->entry); // Kotlin strictly decodes UTF-8.
    if (!name) goto invalid;
    size_t length = strnlen(name, 8193);
    if (!length || length > 8192) goto invalid;
    jbyteArray bytes = (*env)->NewByteArray(env, (jsize)length);
    if (bytes) (*env)->SetByteArrayRegion(env, bytes, 0, (jsize)length, (const jbyte *)name);
    active = NULL;
    return bytes;
invalid:
    active = NULL;
    decoder_error(env, r);
    return NULL;
}

JNIEXPORT jlong JNICALL API(size)(JNIEnv *env, jobject self, jlong handle) {
    (void)env; (void)self;
    return archive_entry_size(((Reader *)(intptr_t)handle)->entry);
}
JNIEXPORT jboolean JNICALL API(directory)(JNIEnv *env, jobject self, jlong handle) {
    (void)env; (void)self;
    return archive_entry_filetype(((Reader *)(intptr_t)handle)->entry) == AE_IFDIR;
}
JNIEXPORT jint JNICALL API(block)(JNIEnv *env, jobject self, jlong handle, jbyteArray out) {
    (void)self;
    Reader *r = (Reader *)(intptr_t)handle;
    active = r;
    la_ssize_t n = archive_read_data(r->archive, r->output_buf, sizeof(r->output_buf));
    active = NULL;
    if (n < 0 || r->exhausted) { decoder_error(env, r); return 0; }
    if (n) (*env)->SetByteArrayRegion(env, out, 0, (jsize)n, (const jbyte *)r->output_buf);
    return (jint)n;
}
JNIEXPORT void JNICALL API(close)(JNIEnv *env, jobject self, jlong handle) {
    (void)env; (void)self;
    dispose((Reader *)(intptr_t)handle);
}
