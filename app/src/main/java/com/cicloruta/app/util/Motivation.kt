package com.cicloruta.app.util

object Motivation {
    private val messages = listOf(
        "5 km mas cerca de tu meta. Sigue pedaleando!",
        "Excelente ritmo. La bici agradece tu constancia.",
        "Cada pedalada cuenta. Vas muy bien!",
        "Tu esfuerzo de hoy sera tu energia de manana.",
        "Ritmo perfecto. Hidratate y sigue asi!",
        "Estas mas fuerte de lo que crees. Dale!",
        "Nuevo tramo completado. Disfruta el paisaje.",
        "La carretera es tuya. Manten la cadencia!"
    )

    fun random(): String = messages.random()
}
