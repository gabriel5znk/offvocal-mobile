(function () {
  "use strict";

  var REPO_OWNER = "gabriel5znk";
  var REPO_NAME = "offvocal-mobile";
  var LATEST_API = "https://api.github.com/repos/" + REPO_OWNER + "/" + REPO_NAME + "/releases/latest";
  var FALLBACK_APK_URL = "https://github.com/" + REPO_OWNER + "/" + REPO_NAME + "/releases/latest/download/app-release.apk";
  var LOCAL_APK_PATH = "./app-release.apk";
  var LOCAL_META_PATH = "./apk-meta.json";
  var LANG_STORAGE_KEY = "offvocal_lang";

  var TRANSLATIONS = {
    en: {
      pageTitle: "OffVocal Mobile — Open-Source Offline Android Music Player & Local AI Vocal Separator",
      metaDescription: "OffVocal Mobile is a free, open-source, lightweight offline Android music player with on-device AI vocal separation. Zero ads, zero telemetry, zero paywalls, automatic multi-queues, Musicolet backup import, local recaps, and customizable widgets.",
      skipLink: "Skip to content",
      navLabel: "Primary",
      navFeatures: "Features",
      navEngine: "Engine",
      navFaq: "FAQ",
      langGroupLabel: "Language",
      heroCaption: "Open Source · Offline Android Music Player · On-Device AI Karaoke",
      leadCopy: "A lightweight, 100% free, open-source offline music player for Android built for daily listening and instant local karaoke. Zero ads, zero telemetry, zero paywalls, and a clean interface free of social feeds or \"Discover\" clutter — with automatic multi-queues, Musicolet backup import, local stats recaps, and optional on-device vocal separation in RAM.",
      downloadApk: "Download APK",
      viewSource: "View source code",
      red1Caption: "No ads · No telemetry · No paid tier · No social feed",
      red1Heading: "FREE. LOCAL.<br>NO BLOAT.",
      specFreeLabel: "Open source, zero tracking, zero subscriptions, every feature unlocked",
      specSizeLabel: "Lightweight R8-shrunk APK with zero streaming SDKs or \"Discover\" filler",
      specBufferLabel: "On-device vocal separation inside memory with zero stem files on disk",
      specPitchLabel: "Independent pitch shift, speed control, and A–B loop for practice",
      featuresCaption: "Daily music player + karaoke studio",
      featuresHeading: "Everything you need for local music, nothing you did not ask for",
      feat1Title: "Clean, private, and 100% unlocked",
      feat1Desc: "No accounts, no cloud lock-in, no ads, no analytics, and no paywalled \"Pro\" features. The interface focuses exclusively on your files — no algorithmic recommendations, no podcasts tab, and no social noise. Playback starts in normal Original audio mode out of the box and remembers your last mode choice.",
      feat2Title: "Automatic multi-queues & tactile reordering",
      feat2Desc: "Inspired by Musicolet: playing a different folder, album, artist, playlist, or search automatically opens its own queue without erasing your previous place. Every queue persists its track, timestamp, repeat mode, and Fisher-Yates shuffle order in Room, with smooth drag-and-drop handles, play-next, duplicate removal, and long-press multi-select.",
      feat3Title: "Folders, exact covers & smart multi-artist",
      feat3Desc: "Pick directories via native <code>OpenDocumentTree</code> to index audio subfolders automatically while excluding voice notes. Per-file artwork loading eliminates Android MediaStore album cover collisions (with fullscreen viewer and gallery download), while smart multi-artist splitting separates collaborations without breaking band names.",
      feat4Title: "Musicolet backup import & open portability",
      feat4Desc: "Switch without losing years of organization. Import full Musicolet <code>.zip</code> backups (encrypted <code>.mpl</code> playlists, total play counts, and monthly/annual history), standalone <code>.mpl</code> or <code>.m3u</code>/<code>.m3u8</code> playlists, or export and restore your entire library state in an open, human-readable JSON file.",
      feat5Title: "Local listening stats & PNG recaps",
      feat5Desc: "Your listening history stays 100% on your phone with a 30-second anti-skip threshold so quick skips never distort counts. Browse 7-day, monthly, annual, and all-time rankings, preview and save or share monthly and yearly PNG recap posters with your top 5 album covers, or export raw data to CSV and JSON anytime.",
      feat6Title: "Widgets, lyrics, crossfade & sleep timer",
      feat6Desc: "Customize the sleek home-screen widget directly over your real wallpaper (album-adaptive, light, dark, or system theme, transparency, capsule or rounded shape, cover/karaoke/favorites toggles). Includes local synced <code>.lrc</code> and embedded ID3 lyrics, crossfade (0–6 s), RMS volume leveling, sleep timer by minutes or track count, and an optional Karaoke toggle in the media notification.",
      red2Caption: "On-Device DSP Pipeline + ONNX Runtime",
      red2Heading: "44.1 KHZ<br>ON DEVICE.",
      pipelineAria: "Audio processing stages",
      pipeA: "MediaExtractor + MediaCodec",
      pipeB: "Continuous STFT (4096 / 1024)",
      pipeC: "Spleeter FP16 or Mid/Side fallback",
      pipeD: "StemRingBuffer + soft limiter",
      techCaption: "Technical architecture & specs",
      techHeading: "Engineered for speed, privacy, and zero wasted storage",
      ledger1Term: "Neural model",
      ledger1Desc: "Optional on-demand Spleeter 2-stems FP16 (~38 MB, SHA-256 verified) running on <code>onnxruntime-android</code> with 4D tensor <code>[2, 1, 512, 1024]</code> and direct <code>FloatBuffer</code> reads.",
      ledger2Term: "Spectral mask",
      ledger2Desc: "Soft Wiener mask (<code>beta = 1.25</code>), 2-frame crossfade between inferences, sub-bass preservation (65–95 Hz), and stereo cymbal extension above 11 kHz.",
      ledger3Term: "Playback modes",
      ledger3Desc: "Starts in <em>Original</em> (direct bypass with zero inference load to preserve battery). Switch anytime to <em>Instrumental</em> or <em>Vocals only</em> with 0%–100% reduction; your last choice persists across songs.",
      ledger4Term: "Adaptive stability",
      ledger4Desc: "Automatic RAM read-ahead tuning (<code>1.0 s</code> to <code>4.5 s</code>) after warm-up. If a modest CPU cannot sustain real-time AI inference, it falls back seamlessly to Mid/Side stereo separation.",
      ledger5Term: "Backup & formats",
      ledger5Desc: "Imports Musicolet <code>.zip</code> backups, <code>.mpl</code>, <code>.m3u</code>/<code>.m3u8</code>, and OffVocal open JSON backups. Exports <code>.m3u8</code> playlists, full JSON backups, CSV/JSON history, and PNG recap images.",
      ledger6Term: "Privacy & stack",
      ledger6Desc: "Zero telemetry, zero ads, zero trackers. Built with Kotlin 2.0, Jetpack Compose, Material 3, Room (KSP), DataStore, Coil, and <code>MediaSessionCompat</code> for Android 8.0+ (API 26, <code>compileSdk 35</code>).",
      faqCaption: "Questions & answers",
      faqHeading: "Direct answers about OffVocal Mobile",
      faq1Q: "Is OffVocal Mobile really free, open source, and free of ads or telemetry?",
      faq1A: "Yes. The entire app is open source on GitHub with no ads, no tracking SDKs, no user accounts, and no locked Pro tier. Multi-artist splitting, crossfade, volume leveling, stats recaps, backup import/export, and customizable widgets are all included for free. Network access is only used if you choose to download the optional on-device AI model.",
      faq2Q: "Can I use OffVocal as my everyday music player without karaoke enabled?",
      faq2A: "Yes. On first launch OffVocal starts in normal Original audio mode, bypassing all separation DSP for instant playback and minimal battery usage. Whenever you want to sing or practice, switch to Instrumental or Vocals only — OffVocal remembers your last mode until you switch back.",
      faq3Q: "Can I import my playlists and play counts from Musicolet?",
      faq3A: "Yes. From Settings -> Backup and restore, you can select a Musicolet .zip backup directly to import your encrypted .mpl playlists, total play counts, and monthly/annual play history into OffVocal. Standalone .mpl, .m3u, and .m3u8 playlist files are also supported.",
      faq4Q: "Does vocal separation upload my songs or duplicate files on my phone?",
      faq4A: "Never. Everything runs 100% locally on your Android device. Separated vocal and instrumental stems are streamed through a bounded circular buffer in RAM (up to 8 seconds, ~5.6 MB) and discarded automatically — zero temporary audio files are ever written to storage.",
      faq5Q: "How much storage space does the app take?",
      faq5A: "Release builds are compiled strictly for ARM Android devices (arm64-v8a and armeabi-v7a) with R8 code and resource shrinking, bringing the signed APK down to roughly 33 MB (~22–25 MB installed on 64-bit phones). The optional Spleeter FP16 AI model (~38 MB) is downloaded only if you want neural separation.",
      faq6Q: "How do local stats and monthly/annual recaps work?",
      faq6A: "OffVocal logs plays locally in SQLite only after you listen to at least 30 seconds of a song (or 50% of short tracks), preventing skips from inflating counts. You can view 7-day, monthly, yearly, and all-time summaries, preview and save/share PNG recap posters with your top 5 covers, or export everything to JSON and CSV.",
      footerCredit: "Built by gabriel5znk · offvocal-mobile · Open Source",
      footerRepo: "Repository",
      footerReleases: "Releases"
    },
    es: {
      pageTitle: "OffVocal Mobile — Reproductor de música offline open source y separación vocal IA para Android",
      metaDescription: "OffVocal Mobile es un reproductor de música local open source, liviano y 100% gratuito para Android con separación vocal IA en el dispositivo. Sin anuncios, sin telemetría, sin funciones de pago, multicolas automáticas, importador de respaldos de Musicolet, recaps locales y widgets personalizables.",
      skipLink: "Saltar al contenido",
      navLabel: "Principal",
      navFeatures: "Funciones",
      navEngine: "Motor",
      navFaq: "Preguntas",
      langGroupLabel: "Idioma",
      heroCaption: "Open Source · Reproductor offline para Android · Karaoke IA local",
      leadCopy: "Un reproductor de música offline liviano, open source y 100% gratuito para Android, pensado para el día a día y para sacar karaokes al instante en local. Sin anuncios, sin telemetría, sin modo pago y con una interfaz limpia sin relleno social ni pestañas de \"Descubrir\" — con multicolas automáticas, importador de respaldos de Musicolet, estadísticas locales y separación vocal opcional en RAM.",
      downloadApk: "Descargar APK",
      viewSource: "Ver código fuente",
      red1Caption: "Sin anuncios · Sin telemetría · Sin modo pago · Sin relleno social",
      red1Heading: "GRATIS. LOCAL.<br>SIN RELLENO.",
      specFreeLabel: "Código abierto, cero rastreo, cero suscripciones y todas las funciones desbloqueadas",
      specSizeLabel: "APK liviano optimizado con R8, sin SDKs de streaming ni pestañas de \"Descubrir\"",
      specBufferLabel: "Separación vocal local en memoria RAM sin guardar archivos duplicados en disco",
      specPitchLabel: "Cambio de tono independiente, velocidad ajustable y bucle A–B para practicar",
      featuresCaption: "Reproductor diario + estudio karaoke",
      featuresHeading: "Todo lo útil para tu música local, nada de lo que no pediste",
      feat1Title: "Limpio, privado y 100% desbloqueado",
      feat1Desc: "Sin cuentas, sin nube obligatoria, sin anuncios, sin telemetría y sin funciones bloqueadas tras un pago \"Pro\". La interfaz se centra exclusivamente en tus archivos: sin algoritmos de recomendación, sin relleno social ni pestañas de \"Descubrir\". Al abrir la app por primera vez reproduce en modo Original y recuerda siempre tu última elección.",
      feat2Title: "Multicolas automáticas y reordenamiento táctil",
      feat2Desc: "Inspirado en Musicolet: al reproducir otra carpeta, álbum, artista, lista o búsqueda se abre una cola aparte sin perder dónde ibas. Cada cola guarda en Room su pista, posición exacta, repetición y orden aleatorio Fisher-Yates, con arrastre fluido, poner como siguiente, eliminar duplicados y selección múltiple.",
      feat3Title: "Carpetas, portadas exactas y multiartista inteligente",
      feat3Desc: "Selecciona directorios nativos vía <code>OpenDocumentTree</code> para indexar subcarpetas con audio dejando fuera notas de voz. La carga de portadas por archivo elimina las colisiones de MediaStore (con visor en pantalla completa y descarga a galería), y el soporte multiartista separa colaboraciones sin romper nombres de bandas.",
      feat4Title: "Importador de Musicolet y portabilidad abierta",
      feat4Desc: "Cambia sin perder años de biblioteca. Importa directamente respaldos <code>.zip</code> de Musicolet (listas <code>.mpl</code> cifradas, recuentos totales e historial mensual/anual), listas <code>.mpl</code> o <code>.m3u</code>/<code>.m3u8</code> sueltas, o exporta y restaura todo en un archivo JSON abierto y legible.",
      feat5Title: "Estadísticas locales y recaps en imagen PNG",
      feat5Desc: "Tu historial se guarda 100% en tu teléfono con umbral anti-saltos de 30 segundos para no inflar estadísticas. Consulta resúmenes de 7 días, por mes, por año o histórico completo, previsualiza y descarga o comparte imágenes PNG con las portadas de tus 5 canciones más escuchadas, o exporta tus datos en CSV y JSON.",
      feat6Title: "Widgets, letras, crossfade y temporizador",
      feat6Desc: "Personaliza el widget estilizado directamente sobre tu fondo de pantalla real (tema adaptativo por portada, claro, oscuro o sistema, transparencia, forma cápsula o redondeada y botones de portada, karaoke o favoritas). Incluye letras locales <code>.lrc</code> sincronizadas e ID3, crossfade (0–6 s), nivelación de volumen, temporizador por minutos o canciones y botón de karaoke configurable en la notificación.",
      red2Caption: "Cadena DSP local + ONNX Runtime",
      red2Heading: "44.1 KHZ<br>100% LOCAL.",
      pipelineAria: "Etapas del procesamiento de audio",
      pipeA: "MediaExtractor + MediaCodec",
      pipeB: "STFT continuo (4096 / 1024)",
      pipeC: "Spleeter FP16 o respaldo Mid/Side",
      pipeD: "StemRingBuffer + limitador suave",
      techCaption: "Arquitectura técnica y especificaciones",
      techHeading: "Diseñado para velocidad, privacidad y cero espacio desperdiciado",
      ledger1Term: "Modelo neuronal",
      ledger1Desc: "Modelo opcional Spleeter 2-stems FP16 (~38 MB, verificado con SHA-256) bajo demanda sobre <code>onnxruntime-android</code> con tensor 4D <code>[2, 1, 512, 1024]</code> y lectura directa de <code>FloatBuffer</code>.",
      ledger2Term: "Máscara espectral",
      ledger2Desc: "Máscara Wiener suave (<code>beta = 1.25</code>), fundido cruzado de 2 tramas entre inferencias, preservación de subgraves (65–95 Hz) y extensión de platillos estéreo sobre 11 kHz.",
      ledger3Term: "Modos de audio",
      ledger3Desc: "Empieza en <em>Original</em> (paso directo sin inferencia para ahorrar batería). Cambia cuando quieras a <em>Instrumental</em> o <em>Solo voz</em> con reducción de 0 % a 100 %; tu último modo se mantiene entre canciones.",
      ledger4Term: "Estabilidad adaptativa",
      ledger4Desc: "Ajuste automático del búfer en RAM (<code>1.0 s</code> a <code>4.5 s</code>) tras el calentamiento. Si una CPU modesta no sostiene IA en tiempo real, cambia sin cortes a separación estéreo Mid/Side.",
      ledger5Term: "Respaldos y formatos",
      ledger5Desc: "Importa respaldos <code>.zip</code> de Musicolet, <code>.mpl</code>, <code>.m3u</code>/<code>.m3u8</code> y JSON abiertos de OffVocal. Exporta listas <code>.m3u8</code>, respaldos JSON, historial CSV/JSON e imágenes PNG de resumen.",
      ledger6Term: "Privacidad y stack",
      ledger6Desc: "Cero telemetría, cero anuncios y cero rastreadores. Construido con Kotlin 2.0, Jetpack Compose, Material 3, Room (KSP), DataStore, Coil y <code>MediaSessionCompat</code> para Android 8.0+ (API 26, <code>compileSdk 35</code>).",
      faqCaption: "Preguntas y respuestas",
      faqHeading: "Respuestas directas sobre OffVocal Mobile",
      faq1Q: "¿OffVocal Mobile es realmente gratis, open source y sin anuncios ni telemetría?",
      faq1A: "Sí. Toda la app es código abierto en GitHub, sin anuncios, sin SDKs de rastreo, sin cuentas y sin modo pago. El soporte multiartista, crossfade, nivelación de volumen, estadísticas con recaps, importación/exportación de respaldos y widgets personalizables son gratuitos. El acceso a red solo se usa si decides descargar el modelo opcional de IA.",
      faq2Q: "¿Puedo usar OffVocal como reproductor diario normal sin modo karaoke?",
      faq2A: "Sí. Al instalarla por primera vez, OffVocal arranca en modo de audio Original (paso directo sin procesamiento de separación ni consumo extra de batería). Cuando quieras cantar o practicar, cambias a Instrumental o Solo voz y recuerda tu última selección hasta que vuelvas a cambiarla.",
      faq3Q: "¿Puedo migrar mis listas y conteos de reproducción desde Musicolet?",
      faq3A: "Sí. Desde Ajustes -> Respaldo y restauración puedes elegir directamente un archivo .zip exportado de Musicolet para importar tus listas .mpl cifradas, recuentos totales e historial mensual y anual. También admite archivos .mpl, .m3u y .m3u8 sueltos.",
      faq4Q: "¿La separación vocal sube mis canciones a internet o duplica archivos en el celular?",
      faq4A: "Nunca. Todo ocurre 100% en tu dispositivo Android. Las pistas de voz e instrumental se procesan en un búfer circular en RAM (máximo 8 segundos, ~5.6 MB) y se descartan al vuelo: jamás se guardan archivos temporales de audio en tu almacenamiento.",
      faq5Q: "¿Cuánto espacio ocupa la aplicación?",
      faq5A: "Las compilaciones release están filtradas para arquitectura ARM Android (arm64-v8a y armeabi-v7a) y optimizadas con R8, logrando un APK firmado de ~33 MB (~22–25 MB instalados en equipos de 64 bits). El modelo de IA Spleeter FP16 (~38 MB) es totalmente opcional y se descarga solo si lo necesitas.",
      faq6Q: "¿Cómo funcionan las estadísticas locales y los recaps mensuales o anuales?",
      faq6A: "OffVocal registra cada reproducción localmente en SQLite solo tras escuchar al menos 30 segundos (o la mitad en canciones cortas), evitando que los saltos distorsionen los datos. Puedes ver resúmenes de 7 días, por mes, por año o totales, previsualizar y descargar o compartir imágenes PNG con las portadas de tu top 5, o exportar tu historial a JSON y CSV.",
      footerCredit: "Desarrollado por gabriel5znk · offvocal-mobile · Código abierto",
      footerRepo: "Repositorio",
      footerReleases: "Versiones"
    }
  };

  var currentLang = "en";
  var latestDownloadState = {
    apkUrl: FALLBACK_APK_URL,
    versionLabel: "",
    sizeLabel: ""
  };

  function detectDefaultLanguage() {
    try {
      var saved = window.localStorage.getItem(LANG_STORAGE_KEY);
      if (saved === "es" || saved === "en") return saved;
    } catch (_) {
      // Ignore storage errors in restricted contexts
    }

    var primary = "";
    if (Array.isArray(navigator.languages) && navigator.languages.length > 0) {
      primary = String(navigator.languages[0] || "");
    } else if (typeof navigator.language === "string") {
      primary = navigator.language;
    }

    var normalized = primary.trim().toLowerCase();
    if (normalized === "es" || normalized.indexOf("es-") === 0 || normalized.indexOf("es_") === 0) {
      return "es";
    }
    return "en";
  }

  function applyLanguage(lang, persist) {
    currentLang = lang === "es" ? "es" : "en";
    var dict = TRANSLATIONS[currentLang];

    document.documentElement.setAttribute("lang", currentLang);
    document.title = dict.pageTitle;

    var metaDesc = document.getElementById("meta-description");
    if (metaDesc) {
      metaDesc.setAttribute("content", dict.metaDescription);
    }

    var textNodes = document.querySelectorAll("[data-i18n]");
    for (var i = 0; i < textNodes.length; i++) {
      var key = textNodes[i].getAttribute("data-i18n");
      if (key && Object.prototype.hasOwnProperty.call(dict, key)) {
        textNodes[i].textContent = dict[key];
      }
    }

    var htmlNodes = document.querySelectorAll("[data-i18n-html]");
    for (var j = 0; j < htmlNodes.length; j++) {
      var htmlKey = htmlNodes[j].getAttribute("data-i18n-html");
      if (htmlKey && Object.prototype.hasOwnProperty.call(dict, htmlKey)) {
        htmlNodes[j].innerHTML = dict[htmlKey];
      }
    }

    var ariaNodes = document.querySelectorAll("[data-i18n-aria]");
    for (var k = 0; k < ariaNodes.length; k++) {
      var ariaKey = ariaNodes[k].getAttribute("data-i18n-aria");
      if (ariaKey && Object.prototype.hasOwnProperty.call(dict, ariaKey)) {
        ariaNodes[k].setAttribute("aria-label", dict[ariaKey]);
      }
    }

    var langButtons = document.querySelectorAll("[data-lang-option]");
    for (var m = 0; m < langButtons.length; m++) {
      var opt = langButtons[m].getAttribute("data-lang-option");
      langButtons[m].setAttribute("aria-pressed", opt === currentLang ? "true" : "false");
    }

    renderDownloadButton();

    if (persist) {
      try {
        window.localStorage.setItem(LANG_STORAGE_KEY, currentLang);
      } catch (_) {
        // Ignore storage errors
      }
    }
  }

  function bindLanguageSwitch() {
    var langButtons = document.querySelectorAll("[data-lang-option]");
    for (var i = 0; i < langButtons.length; i++) {
      langButtons[i].addEventListener("click", function (event) {
        var nextLang = event.currentTarget.getAttribute("data-lang-option");
        if (nextLang === "es" || nextLang === "en") {
          applyLanguage(nextLang, true);
        }
      });
    }
  }

  function formatMb(bytes) {
    if (typeof bytes !== "number" || bytes <= 0) return "";
    return (bytes / (1024 * 1024)).toFixed(1) + " MB";
  }

  function isSafeUrl(url) {
    if (typeof url !== "string") return false;
    return url === LOCAL_APK_PATH || url.indexOf("https://github.com/" + REPO_OWNER + "/" + REPO_NAME + "/") === 0;
  }

  function renderDownloadButton() {
    var btn = document.getElementById("apk-download-btn");
    if (!btn) return;
    var safeUrl = isSafeUrl(latestDownloadState.apkUrl) ? latestDownloadState.apkUrl : FALLBACK_APK_URL;
    btn.setAttribute("href", safeUrl);
    btn.setAttribute("download", "app-release.apk");

    var dict = TRANSLATIONS[currentLang];
    var parts = [dict.downloadApk];
    if (latestDownloadState.versionLabel) parts.push(latestDownloadState.versionLabel);
    if (latestDownloadState.sizeLabel) parts.push("(" + latestDownloadState.sizeLabel + ")");
    btn.textContent = parts.join(" ");
  }

  function checkLocalApk() {
    return Promise.all([
      fetch(LOCAL_APK_PATH, { method: "HEAD", cache: "no-store" })
        .then(function (res) {
          if (!res.ok) return 0;
          var len = Number(res.headers.get("content-length") || "0");
          return len > 1000000 ? len : 0;
        })
        .catch(function () { return 0; }),
      fetch(LOCAL_META_PATH, { cache: "no-store" })
        .then(function (res) { return res.ok ? res.json() : null; })
        .catch(function () { return null; })
    ]).then(function (results) {
      return { size: results[0], meta: results[1] };
    });
  }

  function init() {
    bindLanguageSwitch();
    applyLanguage(detectDefaultLanguage(), false);

    Promise.all([
      checkLocalApk(),
      fetch(LATEST_API, { headers: { Accept: "application/vnd.github+json" } })
        .then(function (r) { return r.ok ? r.json() : null; })
        .catch(function () { return null; })
    ]).then(function (results) {
      var local = results[0];
      var release = results[1];
      var tag = release && typeof release.tag_name === "string" ? release.tag_name : "";
      var assets = release && Array.isArray(release.assets) ? release.assets : [];
      var apkAsset = assets.find(function (a) {
        return a && typeof a.name === "string" && a.name.toLowerCase() === "app-release.apk";
      }) || assets.find(function (a) {
        return a && typeof a.name === "string" && a.name.toLowerCase().endsWith(".apk");
      });

      var remoteUrl = apkAsset && typeof apkAsset.browser_download_url === "string"
        ? apkAsset.browser_download_url
        : FALLBACK_APK_URL;
      var remoteSize = apkAsset && typeof apkAsset.size === "number" ? apkAsset.size : 0;

      // Only serve the bundled local APK when it matches the latest published release.
      var localTag = local.meta && typeof local.meta.tag === "string" ? local.meta.tag : "";
      var localMatchesRelease = false;
      if (local.size > 0) {
        if (!release) {
          localMatchesRelease = true;
        } else if (localTag && tag && localTag === tag && (remoteSize === 0 || local.size === remoteSize)) {
          localMatchesRelease = true;
        } else if (!localTag && remoteSize > 0 && local.size === remoteSize) {
          localMatchesRelease = true;
        }
      }

      latestDownloadState.apkUrl = localMatchesRelease ? LOCAL_APK_PATH : remoteUrl;
      latestDownloadState.versionLabel = tag || localTag;
      latestDownloadState.sizeLabel = remoteSize > 0
        ? formatMb(remoteSize)
        : (local.size > 0 ? formatMb(local.size) : "");
      renderDownloadButton();
    });
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", init);
  } else {
    init();
  }
})();
