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
seguridad en la nube, el token nunca se guarda en claro en el teléfono y caduca a los 7 días.

## Conexión: el panel corre en tu PC
El LiveOpsDashboard corre local en tu PC (`Dev_Panel_ALittleOffTheShelf.bat` o `npm start`, puerto 3080).
La app se conecta a él por la red Wi-Fi: en el login toca **Find panel on Wi-Fi** y busca el PC automáticamente,
o escribe su IP (por ejemplo `192.168.1.20`, se asume `http://` y el puerto 3080).
- El teléfono y el PC tienen que estar en la misma red Wi-Fi.
- La primera vez Windows puede preguntar si permite a Node.js en redes privadas: acepta, o abre el puerto 3080 en el firewall.
- La conexión es `http://` dentro de tu red, igual que el panel en el navegador. Úsalo en redes de confianza.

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
Copia la línea `ADMIN_TOTP_SECRET=...` al archivo `.env` del LiveOpsDashboard, agrega el mismo secreto a tu app
autenticadora y reinicia el panel. El panel web también pedirá el código desde ese momento.

## Compilar
- **Android Studio**: abrir esta carpeta → *Run*. Requiere JDK 17 y Android SDK 35.
- **Línea de comandos**: `gradlew assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`.
- **GitHub Actions**: `.github/workflows/build-apk.yml` compila debug y release y deja los APK como artefacto.

La dirección del panel se cambia en la pantalla de login (toca la franja de estado). El puerto por defecto está en
`app/build.gradle.kts` (`DEFAULT_SERVER_PORT`).

Para distribuir la release, crea tu propio keystore y reemplaza `signingConfig` en `app/build.gradle.kts`
(hoy firma con la clave debug para poder instalarla de inmediato).
