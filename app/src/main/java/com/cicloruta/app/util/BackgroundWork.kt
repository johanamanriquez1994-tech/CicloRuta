package com.cicloruta.app.util

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Scope de proceso para escrituras que deben sobrevivir al cierre del servicio. */
object BackgroundWork {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
}
