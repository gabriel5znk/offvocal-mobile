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
      pageTitle: "OffVocal Mobile — Local music player and vocal separation",
      metaDescription: "OffVocal Mobile: local Android music player with 100% on-device semi-real-time vocal separation and zero stem disk caching.",
      skipLink: "Skip to content",
      navLabel: "Primary",
      navEngine: "Engine",
      navFeatures: "Features",
      langGroupLabel: "Language",
      heroCaption: "Android · Kotlin · Jetpack Compose · On-Device ONNX",
      leadCopy: "Local music player for Android inspired by the Musicolet workflow. Separates vocals and accompaniment in semi-real time inside RAM, without uploading audio to servers or duplicating files on disk.",
      downloadApk: "Download APK",
      viewSource: "View source code",
      red1Caption: "On-device processing · Zero stem disk caching",
      red1Heading: "ZERO DISK.<br>SEMI-REAL.",
      specModelLabel: "Spleeter 2-stems FP16 model verified with SHA-256",
      specBufferLabel: "Circular ring buffer with local read-ahead",
      specPitchLabel: "Pitch transposition without altering tempo",
      featuresCaption: "Interface and library",
      featuresHeading: "Built to play local MP3 files without friction",
      feat1Title: "System folders with subfolders",
      feat1Desc: "Native directory selection through <code>OpenDocumentTree</code>. Picking an organized folder automatically indexes all of its audio subfolders while keeping voice notes and system sounds out.",
      feat2Title: "Multiple independent queues",
      feat2Desc: "Room persistence to keep several queues running in parallel. Each queue remembers its current track, exact playback position, repeat mode, and Fisher-Yates shuffle order with no premature repeats.",
      feat3Title: "Smooth scrolling and fast navigation",
      feat3Desc: "Isolated recompositions so playback progress ticks never slow down library lists. Includes a draggable fast scrollbar with letter or index bubble, persistent search history, and exact scroll preservation when returning from the player.",
      feat4Title: "Practical playback utilities",
      feat4Desc: "3-column album grid, smart playlists (<em>All songs</em> and <em>Recently added</em>), configurable sorting, technical track inspection via <code>MediaExtractor</code>, and a sleep timer by minutes or end of track.",
      red2Caption: "DSP Pipeline + ONNX Runtime",
      red2Heading: "44.1 KHZ<br>ON DEVICE.",
      pipelineAria: "Audio processing stages",
      pipeA: "MediaExtractor + MediaCodec",
      pipeB: "Continuous STFT (4096 / 1024)",
      pipeC: "Spleeter FP16 or Mid/Side fallback",
      pipeD: "StemRingBuffer + soft limiter",
      techCaption: "Adaptive vocal separation",
      techHeading: "Live karaoke controls and automatic RTF fallback",
      ledger1Term: "Neural input",
      ledger1Desc: "4D tensor <code>[2, 1, 512, 1024]</code> on <code>onnxruntime-android</code> with a pre-initialized complex ring buffer and direct <code>FloatBuffer</code> reads.",
      ledger2Term: "Spectral mask",
      ledger2Desc: "Soft Wiener mask (<code>beta = 1.25</code>), 2-frame crossfade between inferences, sub-bass preservation (65–95 Hz), and stereo cymbal extension above 11 kHz.",
      ledger3Term: "RTF presets",
      ledger3Desc: "Automatic RAM buffer selection (<code>1.0 s</code>, <code>1.8 s</code>, <code>3.0 s</code>, <code>4.5 s</code>) after warm-up. If the CPU cannot sustain real-time speed, it falls back to Mid/Side stereo separation with harmonic VAD.",
      ledger4Term: "Mix modes",
      ledger4Desc: "<em>Original</em> (direct bypass without inference to save battery), <em>Instrumental</em>, and <em>Vocals only</em> with attenuation from 0% to 100% in 5% steps.",
      ledger5Term: "Android stack",
      ledger5Desc: "Kotlin 2.0, Gradle 8.10.2 (Kotlin DSL), Jetpack Compose, Material 3, Room (KSP), DataStore, Coil, and <code>MediaSessionCompat</code>.",
      ledger6Term: "Requirements",
      ledger6Desc: "Android 8.0+ (API 26) · <code>compileSdk 35</code> · Audio read permission, plus network access solely for on-demand model downloads.",
      footerCredit: "Built by gabriel5znk · offvocal-mobile",
      footerRepo: "Repository",
      footerReleases: "Releases"
    },
    es: {
      pageTitle: "OffVocal Mobile — Reproductor local y separación vocal",
      metaDescription: "OffVocal Mobile: reproductor de música local para Android con separación vocal en tiempo semi-real 100 % en el dispositivo, sin caché de pistas en disco.",
      skipLink: "Saltar al contenido",
      navLabel: "Principal",
      navEngine: "Motor",
      navFeatures: "Funciones",
      langGroupLabel: "Idioma",
      heroCaption: "Android · Kotlin · Jetpack Compose · ONNX en el dispositivo",
      leadCopy: "Reproductor de música local para Android inspirado en el flujo de trabajo de Musicolet. Separa voz e instrumental en tiempo semi-real dentro de la memoria RAM, sin subir audio a servidores y sin duplicar archivos en disco.",
      downloadApk: "Descargar APK",
      viewSource: "Ver código fuente",
      red1Caption: "Procesamiento local · Cero caché de pistas en disco",
      red1Heading: "SIN DISCO.<br>SEMI-REAL.",
      specModelLabel: "Modelo Spleeter 2-stems FP16 verificado con SHA-256",
      specBufferLabel: "Búfer circular con lectura adelantada local",
      specPitchLabel: "Transposición de tono sin alterar la velocidad",
      featuresCaption: "Interfaz y biblioteca",
      featuresHeading: "Diseñado para escuchar MP3 locales sin fricción",
      feat1Title: "Carpetas del sistema con subcarpetas",
      feat1Desc: "Selección nativa mediante <code>OpenDocumentTree</code>. Al elegir un directorio ordenado se indexan automáticamente todas sus subcarpetas con audio, dejando fuera notas de voz y sonidos del sistema.",
      feat2Title: "Múltiples colas independientes",
      feat2Desc: "Persistencia en Room para mantener varias colas en paralelo. Cada cola recuerda su pista actual, posición exacta, modo de repetición y permutación aleatoria Fisher-Yates sin repeticiones prematuras.",
      feat3Title: "Desplazamiento fluido y navegación rápida",
      feat3Desc: "Recomposiciones aisladas para que el avance de reproducción no frene las listas. Incluye una barra de desplazamiento rápido arrastrable con indicador de letra o índice, búsqueda con historial persistente y conservación exacta de la posición al volver del reproductor.",
      feat4Title: "Utilidades prácticas de reproducción",
      feat4Desc: "Cuadrícula de álbumes de 3 columnas, listas inteligentes (<em>Todas las canciones</em> y <em>Agregadas recientemente</em>), ordenación configurable, información técnica de pista vía <code>MediaExtractor</code> y temporizador de apagado por minutos o fin de pista.",
      red2Caption: "Cadena DSP + ONNX Runtime",
      red2Heading: "44.1 KHZ<br>100% LOCAL.",
      pipelineAria: "Etapas del procesamiento de audio",
      pipeA: "MediaExtractor + MediaCodec",
      pipeB: "STFT continuo (4096 / 1024)",
      pipeC: "Spleeter FP16 o respaldo Mid/Side",
      pipeD: "StemRingBuffer + limitador suave",
      techCaption: "Separación vocal adaptativa",
      techHeading: "Control de karaoke en vivo y respaldo automático por RTF",
      ledger1Term: "Entrada neuronal",
      ledger1Desc: "Tensor 4D <code>[2, 1, 512, 1024]</code> sobre <code>onnxruntime-android</code> con búfer circular complejo preinicializado y lectura directa de <code>FloatBuffer</code>.",
      ledger2Term: "Máscara espectral",
      ledger2Desc: "Máscara Wiener suave (<code>beta = 1.25</code>), fundido cruzado de 2 tramas entre inferencias, preservación de subgraves (65–95 Hz) y extensión de platillos estéreo sobre 11 kHz.",
      ledger3Term: "Preajustes RTF",
      ledger3Desc: "Selección automática del búfer en RAM (<code>1.0 s</code>, <code>1.8 s</code>, <code>3.0 s</code>, <code>4.5 s</code>) tras el calentamiento inicial. Si la CPU no sostiene tiempo real, cambia al respaldo estéreo Mid/Side con VAD armónico.",
      ledger4Term: "Modos de mezcla",
      ledger4Desc: "<em>Original</em> (paso directo sin inferencia para ahorrar batería), <em>Instrumental</em> y <em>Solo voz</em> con atenuación de 0 % a 100 % en pasos de 5 %.",
      ledger5Term: "Tecnologías Android",
      ledger5Desc: "Kotlin 2.0, Gradle 8.10.2 (Kotlin DSL), Jetpack Compose, Material 3, Room (KSP), DataStore, Coil y <code>MediaSessionCompat</code>.",
      ledger6Term: "Requisitos",
      ledger6Desc: "Android 8.0+ (API 26) · <code>compileSdk 35</code> · Permiso de lectura de audio y acceso a red únicamente para descargar el modelo bajo demanda.",
      footerCredit: "Desarrollado por gabriel5znk · offvocal-mobile",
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
      // If GitHub Pages lags behind a new release (or CDN cache is stale), link directly
      // to the latest release asset binary instead of serving an older APK.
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
