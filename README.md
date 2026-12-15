# Live-Ops Studio · Android

App nativa (Kotlin + Jetpack Compose) del panel **A Little Off the Shelf · Live-Ops Studio**, con el mismo diseño
(bosque, pergamino, latón y la fuente Fredoka) adaptado a teléfono.

## Standalone: no depende de tu PC
La app hace por sí misma lo que hace `server.js`: habla directo con el mismo proyecto de **Supabase** (tabla
`live_config` y `cloud_saves`) y con la API pública de **GitHub** para los releases. El juego, el panel de escritorio
y la app ven y escriben los mismos datos, así que puedes administrar desde el teléfono aunque el PC esté apagado.

### Primera vez
1. Copia `SUPABASE_URL` y `SUPABASE_KEY` del `.env` del LiveOpsDashboard.
2. 2FA: la app genera un secreto TOTP (botón *Open authenticator* o *Copy secret*) o puedes pegar el mismo
   `ADMIN_TOTP_SECRET` del panel para usar una sola entrada en tu autenticador. Se confirma con un código.
3. Huella: cifra todo con una clave del Android Keystore ligada a tu huella.

### Cada vez que la abres
**Huella** (descifra la bóveda) → **código 2FA de 6 dígitos**. Se bloquea sola tras 30 s en segundo plano.

### Protecciones
- Supabase URL/KEY y el secreto 2FA solo existen cifrados (AES-256-GCM) con una clave del Keystore que exige
  biometría fuerte en cada uso; si cambian las huellas del teléfono, la clave se invalida y la bóveda se borra.
- 2FA: no acepta el mismo código dos veces; 5 errores = bloqueo de 15 min; 15 errores seguidos = bóveda borrada.
- Sin capturas de pantalla (`FLAG_SECURE`), sin copias de seguridad, solo HTTPS, sin redirecciones con la clave.
- El 2FA se valida en el teléfono (no hay servidor): protege el acceso a la app, pero la `SUPABASE_KEY` es la misma
  que usa el panel. Si el teléfono se pierde, rota la clave en Supabase.

## Secciones
| Pestaña | Qué hace |
|---|---|
| Overview | KPIs en vivo (online, broadcast, festivales, release), MOTD, economía efectiva, despachos rápidos, pausa general |
| Players | Online / vistos recientemente, salas Co-op, insignias, monedas, XP, Goodies Box, Dino Pack, mensaje, menú, drop Co-op, kick, prune, mensaje a todos |
| Broadcast | 6 plantillas, 5 ambientes, sonido, duración, recordatorio de guardar, vista previa estilo HUD, enviar / retirar |
| Events | Interruptor maestro, MOTD, 4 festivales, multiplicadores con cálculo efectivo, publicar |
| More › Badges | DEV / STAFF / HELPER / STREAMER, simulador de nameplate, nombres bloqueados |
| More › Catalog | 120 libros, precio base por género, edición de título/autor/precios |
| More › Releases | Manifiesto del Auto-Updater, importar último release de GitHub, inspector de Cloud Saves |
| More › Beta | Ronda beta, teaser del launcher, códigos por tester (revocar, restaurar, desbloquear, borrar, alertas de fuga) |

Queda solo en el panel de escritorio: *Staff Access & Security* (usa el `OWNER_STAFF_SECRET` y archivos del PC).

## Compilar
- **Android Studio**: abrir esta carpeta → *Run*. Requiere JDK 17 y Android SDK 35.
- **Línea de comandos**: `gradlew assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`.
- **GitHub Actions**: `.github/workflows/build-apk.yml` compila y publica los APK como Release (requiere Actions habilitado en la cuenta).

Para distribuir la release, crea tu propio keystore y reemplaza `signingConfig` en `app/build.gradle.kts`
(hoy firma con la clave debug para poder instalarla de inmediato).
