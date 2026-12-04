# CicloRuta 🚴

**Una app de ciclismo para el teléfono y el reloj, hecha para disfrutar el pedaleo.**

---

## ¿Qué es?

CicloRuta es una aplicación para Android que funciona como ciclocomputador y navegador.
Está pensada **solo para bicicletas**: no tiene modos para auto, moto ni para correr.

Viene en dos partes que trabajan juntas:

- La **app del teléfono**, donde ves el mapa, tus datos y las rutas.
- La **app del reloj** (Wear OS), para mirar lo importante de un vistazo mientras pedaleas.

---

## ¿Para qué sirve?

Cuando sales a andar en bici, CicloRuta te acompaña y te va contando lo que necesitas saber:

- 📏 **Cuánto llevas**: distancia recorrida, tiempo, velocidad actual y calorías quemadas.
- 🗺️ **Dónde estás**: un mapa que sigue tu posición en tiempo real.
- 🧭 **Cómo llegar**: buscas un destino, la app calcula la ruta en bicicleta, la dibuja en el
  mapa y te dice cuánto falta ("Faltan 4,2 km").
- ➡️ **Por dónde ir**: te muestra la próxima indicación ("Gira a la derecha en 120 m").
- 🎉 **Un empujón de ánimo**: cada 5 km completados recibes un mensaje de motivación distinto.
- ⌚ **El reloj como mando**: desde la muñeca puedes ver distancia, tiempo y velocidad, y
  detener la ruta. También iniciarla cuando la app está abierta en el teléfono.

---

## ¿Qué tiene dentro?

- **GPS que no se rinde.** Sigue funcionando aunque apagues la pantalla o cambies de app,
  gracias a un servicio en segundo plano. No necesitas dejar la pantalla encendida.
- **Mapas gratis de OpenStreetMap.** Sin claves, sin cuentas y sin tarjeta de crédito.
  El mapa muestra calles, ciclovías y tu recorrido.
- **Rutas gratuitas para bicicleta.** Se calculan con servicios abiertos basados en
  OpenStreetMap (OSRM y BRouter). Siempre en modo bici, nunca en modo auto.
- **Cálculo de calorías.** Usa tu peso y la intensidad del pedaleo (fórmula MET) para estimar
  lo que quemas. Puedes ajustar tu peso con los botones **−** y **+** en Ajustes.
- **Sincronización con el reloj.** El teléfono le envía los datos al reloj y el reloj le puede
  decir "inicia" o "detiene".
- **Buscador de destinos.** Escribes una calle, plaza o comuna y eliges el resultado exacto
  de una lista antes de trazar la ruta.
- **Historial (opcional).** Si conectas Firebase, tus rutas y tu peso se guardan en la nube.
  Si no lo conectas, la app funciona igual y guarda una copia en el teléfono.

Todo lo esencial funciona **sin pagar nada**: ni mapas, ni rutas, ni GPS.

---

## ¿Cómo se creó?

CicloRuta empezó como una idea y se construyó **paso a paso, conversando con un agente de
inteligencia artificial**. No salió de un generador automático de plantillas: cada pantalla,
cada cálculo y cada permiso se fueron pidiendo, escribiendo, compilando y corrigiendo.

El código está escrito en **Kotlin**, el lenguaje recomendado hoy para Android, y la interfaz
usa **Jetpack Compose**, el sistema moderno para dibujar pantallas. La app del reloj usa la
versión de Compose para Wear OS.

Durante el desarrollo el agente:

1. Escribió la estructura del proyecto y la lógica de distancia, velocidad y calorías.
2. Armó el mapa, el buscador de destinos y el trazado de rutas.
3. Conectó el GPS en segundo plano y el reloj.
4. Compiló la app, la instaló en un emulador Android y fue corrigiendo los errores que
   aparecieron (permisos, colores, tamaños, conexiones).
5. Ajustó la interfaz para que se lea bien al sol y con guantes: letras grandes, botones
   enormes y alto contraste.

El resultado es un proyecto real y funcional, pensado para que una persona pueda instalarlo,
salir a pedalear y entenderlo sin ser experta en tecnología.

---

## Capturas

| Mapa | Ruta en bici |
|------|--------------|
| ![Mapa](docs/capturas/01-mapa-osm.png) | ![Ruta](docs/capturas/02-ruta-ab.png) |

| Ajustes y peso | Buscador de destinos |
|----------------|----------------------|
| ![Ajustes](docs/capturas/03-ajustes-peso.png) | ![Buscador](docs/capturas/04-buscador.png) |

---

## Cómo probarla

1. Instala el APK en un teléfono Android 8 o superior (si lo compilas tú, el archivo queda en
   `app/build/outputs/apk/debug/app-debug.apk`).
2. Abre la app y acepta los permisos de ubicación y notificaciones.
3. Escribe tu peso la primera vez. Se usa para las calorías.
4. Pulsa **INICIAR RUTA**, busca un destino y elige uno de la lista. También puedes salir
   sin destino y simplemente pedalear.
5. Si tienes un reloj Wear OS emparejado, instala también el APK del reloj.

La app no pide claves ni tarjetas. Solo necesita internet para el mapa y para calcular rutas
nuevas; el GPS, el tiempo, las calorías y los avisos funcionan sin conexión.

---

## Créditos

**Creado por J.M. - Johana Manriquez.**

Mapas y datos: © colaboradores de OpenStreetMap.
Ruteo: OSRM (FOSSGIS) y BRouter.

---

## Para desarrolladores

La guía técnica completa (requisitos, compilación, estructura del código, permisos, reloj y
pruebas) está en **[docs/GUIA_TECNICA.md](docs/GUIA_TECNICA.md)**.
