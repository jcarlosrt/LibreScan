# LibreScan

**Escáner de documentos libre para Android.** Sin anuncios, sin suscripciones, sin rastreadores y sin necesidad de Internet.

Nació porque casi todos los escáneres de la tienda son de pago o están llenos de publicidad.
Esta App se paso de version WEB con complementos a Android nativo con Claude como ayudante.

# Qué hace

- 📷 **Escanea con la cámara** o importa fotos de la galería (también desde *Compartir → LibreScan*).
- 📐 **Detecta la hoja sola** y te deja **ajustar las 4 esquinas** con el dedo, con lupa para precisión. Endereza la perspectiva.
- 🎨 **Filtros de documento**: Original, Mejorado (papel blanco y sin sombras), **Grises** y **Blanco y negro**, con control de intensidad. Girar páginas.
- 📄 **PDF o imágenes JPG** (igual a la foto, A4, Carta u Oficio; tres calidades).
- 📤 **Envía o guarda** directo por WhatsApp, Telegram, correo o Google Drive, con cualquier otra app del teléfono, o guárdalo en el teléfono o en tu nube (Drive, OneDrive…).
- 🔤 **OCR sin conexión** (español e inglés) con Tesseract: extrae el texto, corrígelo, cópialo o compártelo.
- 🔒 **Privacidad total**: la app **no pide permiso de Internet**. Tus documentos nunca salen del teléfono.

## Instalar

1. Ve a [**Releases**](../../releases) y descarga `LibreScan.apk` desde el teléfono.
2. Ábrelo. Android pedirá permitir "instalar apps desconocidas" para tu navegador o gestor de archivos: acéptalo.
3. Listo. Las siguientes versiones se instalan encima como actualización.

Requiere Android 8.0 o superior.

> También puedes descargar el APK de cualquier compilación reciente en la pestaña **Actions** → la ejecución más reciente → *Artifacts* (necesitas haber iniciado sesión en GitHub).

## Compilar tú mismo

Con [Android Studio](https://developer.android.com/studio): *File → Open* → carpeta del proyecto → ▶ Run.

Por consola (JDK 17 y Android SDK instalados):

```bash
./gradlew assembleRelease
# APK en app/build/outputs/apk/release/app-release.apk
```

La primera compilación descarga los modelos de OCR (`spa`, `eng` de [tessdata_fast](https://github.com/tesseract-ocr/tessdata_fast)) a `app/src/main/assets/tessdata/`.

Cada `push` a `main` compila el APK en GitHub Actions. Para publicar una versión: en GitHub, *Releases → Draft a new release*, crea la etiqueta `vX.Y.Z` y publícala (o haz `git tag v0.2.0 && git push --tags`). El APK se adjunta solo en unos minutos.

## Cómo está hecho

| Archivo | Qué hace |
|---|---|
| `ImageOps.kt` | Carga de fotos, detección de la hoja (umbral de Otsu + región más grande), corrección de perspectiva y filtros. Sin librerías externas. |
| `PdfJpeg.kt` | Escritor de PDF mínimo que incrusta las páginas como JPEG (PDF livianos). |
| `Ocr.kt` | Envoltorio de Tesseract4Android. |
| `ScanViewModel.kt` | Estado de la app: páginas, edición, PDF y OCR. |
| `ui/` | Pantallas en Jetpack Compose. |

Kotlin · Jetpack Compose · Material 3 · minSdk 26.

## Ideas para colaborar

¿Quieres ayudar? Toma cualquiera de estas, o propón la tuya en [Issues](../../issues):

- [ ] Vista de cámara propia (CameraX) con detección de bordes **en vivo** y captura automática.
- [ ] Mejor detección de bordes (contornos con Canny o un modelo pequeño) para hojas sobre fondos claros.
- [ ] **PDF con texto buscable** (capa de texto invisible del OCR).
- [ ] Modos pizarra y tarjeta de presentación, como el antiguo Lens.
- [ ] Guardar los escaneos entre sesiones e historial de documentos.
- [ ] Más idiomas de OCR descargables y traducción de la interfaz (strings.xml).
- [ ] Publicación en [F-Droid](https://f-droid.org).

Lee [CONTRIBUTING.md](CONTRIBUTING.md) para empezar.

## Firma del APK

Los APK de este repositorio se firman con una clave **pública de la comunidad** (`app/librescan-comunidad.keystore`, contraseña `librescan`), para que cualquier compilación se instale como actualización de la anterior. Esto es cómodo, pero significa que **cualquiera podría firmar una versión modificada con la misma clave**: instala LibreScan solo desde este repositorio. Más adelante conviene pasar a una clave privada guardada en los *secrets* de GitHub.

## Autor

Creado por **JC Ruiz**. Pasado de app web a Android nativo con la ayuda de Claude (IA de Anthropic).

## Licencia

[GPL-3.0](LICENSE). Puedes usar, estudiar, modificar y compartir LibreScan; las versiones modificadas que distribuyas deben seguir siendo libres.

El OCR usa [Tesseract4Android](https://github.com/adaptech-cz/Tesseract4Android) (Apache 2.0) y los modelos de [Tesseract](https://github.com/tesseract-ocr/tessdata_fast) (Apache 2.0).
