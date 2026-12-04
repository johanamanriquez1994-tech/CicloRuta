# CicloRuta — ciclocomputador y navegador GPS para ciclismo (teléfono + Wear OS)

Aplicación Android nativa, exclusivamente para bicicleta. No contiene modos de auto,
moto ni running: el ruteo usa perfiles de ciclismo.

- Teléfono: `com.cicloruta.app` (minSdk 26, targetSdk 35)
- Reloj: `com.cicloruta.wear` (minSdk 30, targetSdk 35)
- Kotlin + Jetpack Compose (Material 3); Wear Compose en el reloj
- **Mapa libre con OpenStreetMap y osmdroid** (sin API key, sin facturación)
- **Ruteo gratis sin claves**: OSRM bicicleta de FOSSGIS, respaldo BRouter (trekking)
- Búsqueda de destinos: Geocoder del sistema + Nominatim (OpenStreetMap)
- Firebase Cloud Firestore opcional para perfil e historial (caché offline incluida)
- FusedLocationProviderClient dentro de un Foreground Service de tipo `location`
- Wearable Data Layer (`MessageClient`) para métricas e iniciar/detener desde la muñeca

No se necesita ninguna tarjeta ni cuenta de Google Cloud para el mapa ni para las rutas.

---

## 1. Claves y archivos

| Dato | ¿Obligatorio? | Para qué |
|------|---------------|----------|
| Nada para mapa y ruteo | — | Tiles OSM + OSRM/BRouter funcionan sin registro |
| `google-services.json` de Firebase | No | Solo para sincronizar peso e historial en Firestore |

Sin Firebase la app funciona completa: guarda el peso y las rutas en el teléfono y las
sincroniza cuando haya configuración disponible. El archivo incluido
`app/google-services.json` es un marcador de posición; reemplázalo por el real si quieres
la nube. Firestore tiene plan gratuito (Spark) sin tarjeta.

### Firebase (opcional)

1. Firebase Console → nuevo proyecto → app Android con package `com.cicloruta.app`.
2. Descarga `google-services.json` a `app/google-services.json`.
3. Firestore Database → crear base de datos.
4. Reglas mínimas de demo (sin Auth):

```
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /users/{deviceId}/{document=**} {
      allow read, write: if true;
    }
  }
}
```

> Estas reglas son abiertas a propósito para la demo. Antes de publicar, agrega Firebase
> Auth y restringe por `uid`. El identificador es `ANDROID_ID` del teléfono.

---

## 2. Compilar e instalar

Requisitos: JDK 17, Android SDK Platform 35, Gradle wrapper incluido. No hay claves que
configurar en `local.properties` (solo `sdk.dir`).

```bash
./gradlew :app:assembleDebug :wear:assembleDebug
./gradlew :app:testDebugUnitTest
```

Salidas:

```
app/build/outputs/apk/debug/app-debug.apk      -> teléfono
wear/build/outputs/apk/debug/wear-debug.apk    -> reloj
```

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb -s <serial_del_reloj> install -r wear/build/outputs/apk/debug/wear-debug.apk
```

El APK del teléfono no contiene el APK del reloj: instala ambos por separado. El proyecto
mantiene `wearApp(project(":wear"))` para que un App Bundle (AAB) incluya Wear en Play.

---

## 3. Conectar el reloj Wear OS

1. Reloj: Ajustes → Sistema → Acerca de → 7 toques en "Número de compilación".
2. Ajustes → Opciones de desarrollador → **Depuración inalámbrica** (misma Wi-Fi que el PC).
3. En el PC:

```bash
adb connect 192.168.1.50:5555
adb -s 192.168.1.50:5555 install -r wear/build/outputs/apk/debug/wear-debug.apk
```

4. Empareja el reloj con el teléfono desde la app **Wear OS** (Bluetooth). Sin ese paso el
   Data Layer no puede intercambiar mensajes.
5. Abre CicloRuta en el reloj: muestra "Vinculado al telefono" al recibir métricas.

> Android 12+ no permite iniciar un foreground service desde segundo plano. **DETENER**
> desde el reloj funciona siempre; **INICIAR** funciona con la app abierta o el servicio
> vivo. Si el sistema lo bloquea, el teléfono muestra una notificación para abrir CicloRuta.

---

## 4. Estructura

```
CicloRuta/
├─ settings.gradle.kts · build.gradle.kts · gradle.properties
├─ local.properties (solo sdk.dir)
├─ README.md
├─ app/
│  ├─ build.gradle.kts           osmdroid, Compose, Location, Wearable, Firestore
│  ├─ google-services.json       marcador de posición (opcional)
│  └─ src/main/
│     ├─ AndroidManifest.xml     sin ninguna clave de Google Maps
│     ├─ res/
│     └─ java/com/cicloruta/app/
│        ├─ CicloRutaApp.kt      configuración de osmdroid (cache, User-Agent)
│        ├─ data/
│        │  ├─ model · local · remote · place
│        │  └─ route/            OsmRouting, OsmInstructions, RouteGeometry, PolylineCodec
│        ├─ tracking/            RideTracker, RideSession, RideTrackingService
│        ├─ wear/                WearBridge, WearCommandService
│        ├─ ui/                  OsmMap, RideScreen, DestinationDialog, Settings
│        └─ util/                Geo, Format, Motivation, BackgroundWork
│  └─ src/test/                  RideTracker, RouteGeometry, OsmInstructions
└─ wear/                         UI Compose del reloj y MessageClient
```

---

## 5. Mapa y ruteo de bicicleta (gratis)

### Mapa

- **osmdroid 6.1.20** con tiles de **OpenStreetMap** (`tile.openstreetmap.org`), sin clave.
- `User-Agent` identificable (`CicloRuta/1.4.0 (com.cicloruta.app)`) y caché en
  almacenamiento privado, como exige la política de tiles de OSM.
- Atribución en el mapa ("© OpenStreetMap contributors") mediante `CopyrightOverlay`.
- Se dibujan la ruta (polyline cian), el destino y la posición del ciclista.
- Cámara: al abrir la app, al recibir la primera posición y al pulsar **INICIAR RUTA** el
  mapa se centra en el ciclista con zoom 16 (vista cercana, no una vista general). En ruta
  sigue la posición; si el ciclista se detiene unos segundos o mueve el mapa con el dedo,
  vuelve a centrarse solo pasados ~4-5 s. Al planificar la ruta (aún sin iniciar) el mapa
  encuadra A–B para mostrar el recorrido completo.

Uso responsable: los tiles públicos de OSM son para uso moderado. Para una app con muchos
usuarios, contrata un proveedor de tiles o aloja el tuyo; el código solo cambia la URL.

### Ruteo

1. **OSRM bicicleta de FOSSGIS** (principal)
   `https://routing.openstreetmap.de/routed-bike/route/v1/driving/{lon},{lat};{lon},{lat}
   ?overview=full&geometries=geojson&steps=true`
   Devuelve distancia, duración, geometría y maniobras. Es una instancia con perfil de
   bicicleta sobre datos OSM, sin clave.
2. **Valhalla de FOSSGIS** (segundo intento)
   `POST https://valhalla1.openstreetmap.de/route` con `"costing":"bicycle"`.
   Devuelve geometría (polyline6) y maniobras ya en español.
3. **BRouter** (respaldo final)
   `https://brouter.de/brouter?lonlats=...&profile=trekking&format=geojson`
   Perfil trekking (bici urbana/mixta). Si OSRM y Valhalla no responden, entrega la
   geometría y la app deriva los giros de los cambios de rumbo (`RouteTurnHints`).

> Nota real: en algunos Android el handshake TLS contra los servidores de FOSSGIS falla
> ("Handshake failed") aunque funcionen desde un PC, y la app cae automáticamente a
> BRouter. El ruteo sigue siendo de bicicleta y las indicaciones se generan igual.

Las maniobras de OSRM se traducen a español (`OsmInstructions`): "Gira a la derecha en
Av. Providencia", "Entra a la rotonda", "Llegaste al destino". El teléfono muestra el
siguiente giro con la distancia ("en 120 m") en un cartel cian sobre el panel.

Distancia restante: `RouteGeometry` proyecta la posición GPS sobre el segmento más cercano
de la polyline, acumula la distancia recorrida sobre la ruta y calcula
`faltante = total - recorrido`; la barra usa la misma fracción. Todo local, sin llamadas
extra ni cuota.

### Calorías

`kcal = MET × peso(kg) × horas`. MET 8.0 si la velocidad instantánea es < 20 km/h y 10.0 si
es ≥ 20 km/h; se integra en cada fix con el `dt` real. Peso desde Firestore o copia local
(75 kg por defecto).

### Mensajes cada 5 km

`RideTracker` compara `floor(distancia/5000)` con el último hito y emite una notificación
con mensaje aleatorio al cruzar 5, 10, 15 km…

---

## 6. Interfaz

- Fondo oscuro `#0B0F12`, datos en blanco/verde/cian para alta visibilidad al sol.
- Distancia 42sp; tiempo y velocidad 32sp; etiquetas 18sp; botón Iniciar/Detener de 80dp
  y texto 26sp; controles secundarios ≥ 56dp.
- Panel inferior semitransparente sobre el mapa + barra de progreso y "Faltan X km".
- Ruta con contorno oscuro de 20 px y línea cian de 12 px; marcadores **A** (inicio) y
  **B** (destino) dibujados sobre el mapa. Con ruta planificada y antes de iniciarla el mapa
  encuadra A–B; al pulsar **INICIAR RUTA** vuelve a la posición actual con zoom 16 y desde
  ahí sigue al ciclista.
- Ajustes: tarjeta redondeada con el peso, botones − / + de 60dp para ajustar de 1 en 1 kg,
  campo numérico editable y **GUARDAR PESO** integrado en la misma tarjeta.
- **Buscador con sugerencias numeradas**: escribe el destino (calle, plaza, comuna o
  ciudad), pulsa **BUSCAR** o la acción del teclado y aparece una lista de hasta 14
  sugerencias con número (1., 2., 3.…) para elegir rápido. Cada fila muestra la distancia
  desde donde estás. Nunca se traza una ruta sin elegir un resultado.
- **Referencias amplias**: si escribes solo "San Bernardo" (sin calle ni número), no hay
  error: se resuelve la comuna con Nominatim y se listan plazas, parques, la municipalidad y
  el estadio dentro de esa comuna, con el nombre buscado siempre primero. Funciona con
  cualquier comuna o ciudad (probado con San Bernardo, Valparaíso y Temuco) y con
  direcciones exactas ("Avenida Colón 500, San Bernardo").
- Splash de 2 segundos con "J.M." y "CicloRuta" antes del mapa (se muestra en cada
  arranque del proceso, no al rotar).
- Ajustes termina con créditos: "Creado por J.M. - Johana Manriquez" y la versión.
- Reloj: distancia 27sp, tiempo 19sp, velocidad 17sp, botón de 52dp, sin mapa.

---

## 7. Wear OS (Data Layer)

| Ruta | Dirección | Contenido |
|------|-----------|-----------|
| `/ride/command` | reloj → teléfono | `START`, `STOP`, `PING` |
| `/ride/state` | teléfono → reloj | JSON con estado, distancia, tiempo, velocidad, calorías |

El teléfono envía estado ~1 vez por segundo mientras el servicio está activo.

---

## 8. Verificación realizada

- `:app:assembleDebug` y `:wear:assembleDebug` compilan; `lintDebug` sin errores.
- Tests JVM: RideTracker (3), RouteGeometry (4), OsmInstructions (3), RouteTurnHints (3) y
  PlaceQuery (8: consultas amplias, orden, recorte de área, etiquetas, distancias).
- Prueba en emulador Android 15 (API 35): mapa OSM con calles y atribución; al abrir la app
  el mapa queda centrado en la posición GPS con zoom 16; búsqueda "San Bernardo" con 14
  sugerencias numeradas y sin mensaje de error; "Valparaíso" y "Temuco" resuelven su comuna
  con plazas y municipalidad; "Avenida Colón 500, San Bernardo" devuelve direcciones
  cercanas; tras mover el mapa con el dedo vuelve a centrarse solo a los ~5 s; **INICIAR
  RUTA** recentra en zoom 16; ruta calculada con el respaldo BRouter (OSRM/Valhalla
  fallaron por TLS en ese emulador); línea gruesa con contorno; marcadores A y B visibles;
  indicación "Gira a la izquierda en 64 m"; tracking con Foreground Service; tarjeta de
  peso con − / + y guardado; splash de 2 s; créditos en Ajustes; aviso de 5 km (probado
  antes). Capturas en `capturas/`.
- El APK del reloj se instaló y su UI renderizó en el emulador de teléfono (sin nodo Wear,
  muestra "Sin conexion"); el intercambio real requiere un reloj emparejado.

## 9. Limitaciones

- Depende de servicios públicos (tiles OSM, OSRM/Valhalla de FOSSGIS, BRouter, Nominatim).
  Sin internet no hay mapa ni rutas nuevas; el tracking GPS, las calorías y los hitos
  siguen funcionando.
- En algunos teléfonos OSRM y Valhalla pueden fallar por TLS; BRouter cubre el ruteo con
  giros derivados de la geometría (sin nombres de calle).
- Sin recálculo automático al desviarse ni indicaciones por voz.
- APK de debug: para publicar usa un keystore de release.
- Los servicios públicos tienen políticas de uso razonable; para producción masiva usa
  infraestructura propia o un proveedor de tiles/ruteo.
