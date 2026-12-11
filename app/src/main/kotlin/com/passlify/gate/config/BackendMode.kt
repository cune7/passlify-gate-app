package com.passlify.gate.config

/** Where the app gets its answers from. */
enum class BackendMode {
    /** `passlify-core-service`. The only mode a release build has. */
    LIVE,

    /** ⚠️ Debug only: the in-memory demo night under `src/debug/.../demo/`, no network at all. */
    DEMO,
}
