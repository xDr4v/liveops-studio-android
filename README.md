# Live-Ops Studio · Android

App nativa (Kotlin + Jetpack Compose) del panel **A Little Off the Shelf · Live-Ops Studio**, con el mismo diseño
(bosque, pergamino, latón y la fuente Fredoka) adaptado a teléfono.

## Acceso: tres llaves
1. **Clave de administrador** (`ADMIN_PASSWORD` del servidor).
2. **Código 2FA de 6 dígitos** (TOTP: Google Authenticator, Aegis, 1Password…). La app **se niega a entrar** si el
   servidor no tiene 2FA activado.
3. **Huella**: el token de sesión se cifra con AES-256-GCM usando una clave del Android Keystore que solo se puede
   usar después de una huella válida (biometría fuerte, en cada uso). Si se agrega o borra una huella del teléfono,
   la clave se invalida y hay que entrar de nuevo con clave + 2FA.

Además: bloqueo automático tras 30 s en segundo plano, sin capturas de pantalla (`FLAG_SECURE`), sin copias de
seguridad en la nube, solo HTTPS en la versión release, el token nunca se guarda en claro y caduca a los 7 días.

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

Queda en el panel de escritorio: *Staff Access & Security* (telemetría del dueño, códigos de staff y Staff UI).

## Antes de usarla: activar 2FA en el servidor
```powershell
cd LiveOpsDashboard
node server.js --setup-2fa
```
Copia `ADMIN_TOTP_SECRET=...` a las variables de entorno de Render (o a `.env`), agrega el mismo secreto a tu app
autenticadora y reinicia. El panel web también pedirá el código desde ese momento.

## Compilar
- **Android Studio**: abrir esta carpeta → *Run*. Requiere JDK 17 y Android SDK 35.
- **Línea de comandos**: `gradlew assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`.
- **GitHub Actions**: `.github/workflows/build-apk.yml` compila debug y release y deja los APK como artefacto.

La versión debug permite `http://` para probar contra el panel local (`http://IP-de-tu-PC:3080`).
La release solo acepta HTTPS. La URL del servidor se cambia en la pantalla de login (toca la franja de estado).
La URL que viene prellenada se define en `app/build.gradle.kts` (`DEFAULT_SERVER_URL`).

Para distribuir la release, crea tu propio keystore y reemplaza `signingConfig` en `app/build.gradle.kts`
(hoy firma con la clave debug para poder instalarla de inmediato).
