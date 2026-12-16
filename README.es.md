<div align="center">

<img src="docs/assets/banner.svg" alt="SincronIA: alarmas de verdad para Google Calendar y Google Tasks, con hábitos, metas y niveles. Hecho con Claude." width="100%">

**Una agenda Android con alarmas de verdad, sincronizada en ambos sentidos con Google Calendar y Google Tasks.**

[![Licencia: MIT](https://img.shields.io/badge/licencia-MIT-blue.svg)](LICENSE)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-1565C0)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-0277BD)

🌐 [English](README.md) · [中文](README.zh-CN.md) · [हिन्दी](README.hi.md) · **Español** · [العربية](README.ar.md) · [Português](README.pt-BR.md)

</div>

---

Los recordatorios de Google Calendar pasan desapercibidos: un sonido de notificación, una vibración y listo. SincronIA convierte tus eventos y tareas en **alarmas que de verdad te despiertan**: a pantalla completa sobre la pantalla de bloqueo, sonando incluso en modo silencio y en "No molestar", con Posponer y Descartar. Todo lo que creas o editas en la app vuelve a Google, y todo lo que cambias en Google aparece en la app.

> **Nota:** la app está en **portugués de Brasil e inglés** y sigue el idioma del teléfono (en Android 13+ también puedes elegirlo solo para la app). ¡Traducirla a otros idiomas es una contribución muy bienvenida!

## Funciones

- **Tres modos, a un toque:** **Agenda** (azul), **Hábitos** (verde) y **Metas** (amarillo). Toca o desliza el título para cambiar.
- **Dos idiomas:** portugués de Brasil e inglés, también en las fechas ("terça-feira, 15 de dezembro" / "Tuesday, December 15").
- Pantalla **Hoy**: saludo, tu nivel, tareas atrasadas, elementos de todo el día, una línea de tiempo con la marca de "ahora" y las tareas completadas hoy.
- **Agenda** como calendario del mes, con un punto de color por cuenta, y **Tareas** (todas tus listas de Google Tasks, con subtareas).
- **Crear, editar y eliminar** eventos y tareas, con sincronización en ambos sentidos. Hasta **3 cuentas de Google**, cada una con su color.
- **Días importantes:** marca un evento como importante y su día recibe un anillo dorado en el calendario.
- **Alarmas de verdad**: pantalla completa con el teléfono bloqueado, notificación con Posponer/Descartar cuando lo estás usando, sonido en modo silencio; las alarmas siguen después de reiniciar, actualizar la app o cambiar de zona horaria.
- Desactivar la alarma de una **serie recurrente completa** de una sola vez.
- **Hábitos:** un calendario del mes al estilo de GitHub, donde cada día se oscurece a medida que cumples más hábitos. Los días perfectos reciben un anillo dorado y las rachas quedan unidas.
- **Metas:** "entrenar 12 veces este mes" o "leer 30 veces", con uno o más hábitos asociados; mensuales o sin fecha límite.
- **XP y niveles:** hábitos, días perfectos, rachas, metas y tareas dan XP. Cada 10 niveles, un **prestigio** desbloquea uno de 11 temas visuales (Naturaleza, Retro, Espacio, Océano…), con animaciones y sonidos propios. Al subir de nivel, un brillo en degradado llega desde la esquina superior derecha de la pantalla, con los colores del tema.
- **Ruleta diaria de XP:** una vez al día, gira por un multiplicador de 0,5x a 2x, o recházalo y haz crecer un pequeño bono del semestre.
- **Widget en la pantalla de inicio** con dos pestañas: la agenda de hoy (completa tareas ahí mismo) y los hábitos de hoy (márcalos directamente).
- **Funciona sin conexión**: los cambios esperan en una cola y se suben solos cuando vuelve internet.
- Ajustes: alarma predeterminada para eventos nuevos, duración de la pospuesta, sonido de la alarma, recordatorio diario de tareas sin hora, intervalo de sincronización, accesos directos a permisos y un diagnóstico exportable sin datos personales.

## Capturas de pantalla

<div align="center">

| **Hoy** | **Agenda** | **Hábitos** |
|:---:|:---:|:---:|
| <img src="docs/assets/screens/en/hoje.png" width="220" alt="Hoy"> | <img src="docs/assets/screens/en/agenda.png" width="220" alt="Agenda"> | <img src="docs/assets/screens/en/habitos.png" width="220" alt="Hábitos"> |
| **Metas** | **Perfil y nivel** | **Ruleta diaria** |
| <img src="docs/assets/screens/en/metas.png" width="220" alt="Metas"> | <img src="docs/assets/screens/en/perfil.png" width="220" alt="Perfil y nivel"> | <img src="docs/assets/screens/en/roleta.png" width="220" alt="Ruleta diaria"> |

**En portugués:**

<img src="docs/assets/screens/pt-BR/hoje.png" width="160" alt="En portugués 1"> <img src="docs/assets/screens/pt-BR/habitos.png" width="160" alt="En portugués 2"> <img src="docs/assets/screens/pt-BR/roleta.png" width="160" alt="En portugués 3">

<sub>Modo demostración, con datos de ejemplo.</sub>

</div>

## Privacidad

- **Sin servidor.** La app habla directamente con las API de Google Calendar y Google Tasks; no existe un servidor de SincronIA.
- Solo dos permisos (scopes): `calendar.events` y `tasks`. Sin API key ni client secret.
- Tus datos se quedan en tu teléfono (Room + DataStore). La copia de seguridad de Android está desactivada, y los registros nunca contienen tokens, correos ni títulos de eventos.
- Los hábitos, las metas, el XP y la ruleta se quedan **solo en tu teléfono** y nunca van a Google. Los niveles están ligados al ID de Google de la cuenta, nunca al correo.
- "Desconectar" revoca el acceso, cancela las alarmas y borra los datos locales.

## Muy pronto en Google Play

> 🚀 Estamos planeando lanzar SincronIA en Google Play, gratis para todos. Mientras tanto, puedes compilarlo tú mismo (ver abajo).

## Cómo usarlo

1. Abre la app e **inicia sesión con tu cuenta de Google**, permitiendo el acceso a Calendar y Tasks.
2. Permite las **notificaciones** y las **alarmas a pantalla completa** cuando la app lo pida. Si falta alguna, una franja en **Hoy** muestra el acceso directo.
3. Tus eventos y tareas aparecen en **Hoy**, **Agenda** y **Tareas**. Desliza hacia abajo en Hoy para sincronizar al instante.
4. Toca **+** para crear un evento o una tarea y elige cuándo suena la alarma: al inicio o unos minutos antes (en las tareas, una hora).
5. Cuando suene la alarma, toca **Posponer** o **Descartar**. En **Perfil** (el avatar de la esquina superior) cambias la alarma predeterminada, la pospuesta, el sonido y el intervalo de sincronización.

> 💡 Para que las alarmas y la sincronización nunca se retrasen, configura el uso de batería de la app como **Sin restricciones** en los ajustes del teléfono.

## Compilarlo tú mismo

Requisitos: Android Studio (o JDK 17+) y el Android SDK (compileSdk 37). La app funciona en Android 8.0 (API 26) o superior.

```bash
git clone https://github.com/GustavoHRX/sincronia.git
cd sincronia
./gradlew assembleDebug test lint
```

- **Modo demostración (sin cuenta de Google):** instala la versión debug y toca **"Entrar em modo demonstração"**. La app se llena de eventos y tareas de ejemplo.
- **Iniciar sesión con Google:** crea tus propios clientes OAuth en Google Cloud (un cliente *Android* con tu SHA-1 de debug y un cliente *Web*), activa las API de Calendar y Tasks y pon el ID del cliente Web en `local.properties`:

  ```properties
  GOOGLE_WEB_CLIENT_ID=123456789-abc.apps.googleusercontent.com
  ```

  La guía paso a paso está en la sección 3.2 de [`docs/ESPECIFICACAO.md`](docs/ESPECIFICACAO.md). Obtén tu SHA-1 con `./gradlew signingReport`.
- **Versión release:** crea un `key.properties` en la raíz del proyecto que apunte a tu propio keystore (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). Sin él, `assembleRelease` genera un APK sin firmar.

> Nunca hagas commit de `local.properties`, `key.properties`, keystores, `google-services.json` ni `client_secret*.json`. El `.gitignore` ya los bloquea.

## Tecnologías

Kotlin · Jetpack Compose + Material 3 · Hilt · Room · DataStore · WorkManager · Retrofit + OkHttp + kotlinx.serialization · Credential Manager + `AuthorizationClient` · `AlarmManager.setAlarmClock()` · Jetpack Glance

```
app/src/main/java/com/sincronia/app/
├── alarm/       receptores de alarma, servicio en primer plano, pantalla completa, notificaciones
├── core/        inicio de sesión, base de datos (Room), red (API de Google), cálculo de alarmas, registros
├── data/        repositorios, sincronización (cola + descarga), ajustes, datos de demostración
├── navigation/  navegación
├── ui/          Hoy, Agenda, Tareas, Hábitos, Metas, niveles y temas, ruleta diaria, editor, perfil, onboarding
└── widget/      widget de la pantalla de inicio (Glance)
```

## Documentación (en portugués)

| Archivo | Qué es |
|---|---|
| [`docs/ESPECIFICACAO.md`](docs/ESPECIFICACAO.md) | Especificación completa: arquitectura, reglas de sincronización, alarmas |
| [`docs/DECISOES.md`](docs/DECISOES.md) | Decisiones y desvíos de la especificación, con fecha y motivo |

## Contribuir

Los issues y pull requests son bienvenidos. Consulta [`CONTRIBUTING.md`](CONTRIBUTING.md).

## Licencia

[MIT](LICENSE) © GustavoHRX
