(function () {
  "use strict";

  var REPO_OWNER = "gabriel5znk";
  var REPO_NAME = "offvocal-mobile";
  var LATEST_API = "https://api.github.com/repos/" + REPO_OWNER + "/" + REPO_NAME + "/releases/latest";
  var FALLBACK_APK_URL = "https://github.com/" + REPO_OWNER + "/" + REPO_NAME + "/releases/latest/download/app-release.apk";
  var LOCAL_APK_PATH = "./app-release.apk";

  function formatMb(bytes) {
    if (typeof bytes !== "number" || bytes <= 0) return "";
    return (bytes / (1024 * 1024)).toFixed(1) + " MB";
  }

  function isSafeUrl(url) {
    if (typeof url !== "string") return false;
    return url === LOCAL_APK_PATH || url.indexOf("https://github.com/" + REPO_OWNER + "/" + REPO_NAME + "/") === 0;
  }

  function updateDownloadButton(apkUrl, versionLabel, sizeLabel) {
    var btn = document.getElementById("apk-download-btn");
    if (!btn) return;
    var safeUrl = isSafeUrl(apkUrl) ? apkUrl : FALLBACK_APK_URL;
    btn.setAttribute("href", safeUrl);
    btn.setAttribute("download", "app-release.apk");

    var parts = ["Descargar APK"];
    if (versionLabel) parts.push(versionLabel);
    if (sizeLabel) parts.push("(" + sizeLabel + ")");
    btn.textContent = parts.join(" ");
  }

  function checkLocalApk() {
    return fetch(LOCAL_APK_PATH, { method: "HEAD", cache: "no-store" })
      .then(function (res) {
        if (!res.ok) return false;
        var len = Number(res.headers.get("content-length") || "0");
        return len > 1000000;
      })
      .catch(function () {
        return false;
      });
  }

  function init() {
    Promise.all([
      checkLocalApk(),
      fetch(LATEST_API, { headers: { Accept: "application/vnd.github+json" } })
        .then(function (r) { return r.ok ? r.json() : null; })
        .catch(function () { return null; })
    ]).then(function (results) {
      var hasLocalApk = results[0];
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
      var targetUrl = hasLocalApk ? LOCAL_APK_PATH : remoteUrl;
      var sizeText = apkAsset ? formatMb(apkAsset.size) : "";
      updateDownloadButton(targetUrl, tag, sizeText);
    });
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", init);
  } else {
    init();
  }
})();
