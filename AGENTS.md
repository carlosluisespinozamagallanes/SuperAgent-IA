# Reglas globales de desarrollo Android en Termux

## 1. Entorno real
- Plataforma: Android ARM64 (`aarch64`) dentro de Termux (`/data/data/com.termux/files`).
- No usar `bwrap` ni sandboxes de escritorio; citar siempre rutas con espacios.
- No instalar Android SDK ni compilar Gradle localmente en Termux: compilar siempre en GitHub Actions.
- Publicar APKs en GitHub Releases (`permissions: contents: write`, `gh release create` o `gh release upload --clobber` con `GH_TOKEN: ${{ github.token }}`), nunca en `upload-artifact`, subiendo `versionCode` y `versionName` en cada entrega.
- Servidores locales de desarrollo deben escuchar en `localhost` o `127.0.0.1` (`3000`, `5173`, `8000`, `8080`). Para abrir URLs o APKs usar `termux-open`; para notificaciones usar `termux-notification` si `termux-api` está instalado.

## 2. Inspección web y diagnóstico Android real
- Chromium headless en Android ARM64: pasar siempre `--no-sandbox --disable-gpu --disable-dev-shm-usage`. No usar `read` sobre `.png` si el endpoint bloquea imágenes; validar DOM, texto y `getBoundingClientRect()`.
- Si Shizuku (`rish`) está disponible (`command -v rish`):
  - Instalar APK: `rish -c "pm install -r /ruta/al/app-debug.apk"`
  - Abrir app: `rish -c "am start -n <paquete>/.MainActivity"`
  - Ver crash exacto: `rish -c "logcat -d -t 150 | grep -E 'AndroidRuntime|FATAL|Exception'"`

## 3. Reglas fijas para Kotlin + Jetpack Compose + Room
- No cambiar versiones en `gradle/libs.versions.toml` ni `build.gradle.kts` cuando aparezcan errores normales de código Kotlin o imports.
- Usar `java.text.SimpleDateFormat` con `java.util.Locale` (nunca `java.util.DateFormat`).
- Importar `FontWeight` desde `androidx.compose.ui.text.font.FontWeight`, `Icons` desde `androidx.compose.material.icons.Icons` e `ImageVector` desde `androidx.compose.ui.graphics.vector.ImageVector`.
- Leer `MaterialTheme.colorScheme` y `stringResource(...)` fuera de callbacks (`onClick`, `items`).
- Inicializar Room Database en `Dispatchers.IO` dentro de `try/catch` con `.fallbackToDestructiveMigration()` para evitar crashes al arrancar.

## 4. Depuración directa sin inventar cambios
- Antes de editar archivos tras un fallo en GitHub Actions, imprimir las líneas exactas y sin truncar del error (`gh run view <ID> --log-failed | grep -B 2 -A 15 -E "FAILURE:|e: \[ksp\]|MissingType|error:"`) y citar la línea real.
- No inventar artefactos ni versiones de Gradle: con KSP, Room usa `androidx.room:room-compiler` (nunca `room-ksp`). Para Kotlin `1.9.22`, usar KSP `1.9.22-1.0.17`, Room `2.6.1` y `kotlinCompilerExtensionVersion = "1.5.10"`.
- Prohibido borrar campos, anotaciones, `ForeignKey` o valores por defecto en entidades `@Entity` o `@Dao` salvo que el compilador señale un error concreto en esa línea.
- Hacer un solo cambio por intento, subir con `git push` y esperar con `gh run watch` antes de probar otra cosa.
