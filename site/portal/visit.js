/*
 * 0gangan.cn 轻量访问统计
 *
 * 由门户发布到 https://0gangan.cn/visit.js，四个站点共用：
 * - 页面首次打开、SPA 路由切换（pushState/replaceState/popstate/hashchange）各记一次 PV；
 * - 同一路径连续触发（例如 replaceState）不会重复计数；
 * - 用 localStorage 里的随机 visitorId 计算 UV，不存个人信息；
 * - 登录态由后端共享 JWT cookie 识别，这里不上报用户身份；
 * - 上报失败静默忽略，不影响页面使用。
 */
(function () {
  'use strict';

  if (window.__ganVisitTrackerLoaded) return;
  window.__ganVisitTrackerLoaded = true;

  var STORAGE_KEY = 'gan_visit_vid';
  var lastSentPath = null;
  var lastKnownPath = null;
  var pending = false;
  var timer = null;

  function randomId() {
    try {
      if (window.crypto && typeof window.crypto.randomUUID === 'function') {
        return window.crypto.randomUUID();
      }
      if (window.crypto && typeof window.crypto.getRandomValues === 'function') {
        var bytes = new Uint8Array(16);
        window.crypto.getRandomValues(bytes);
        return Array.prototype.map.call(bytes, function (b) {
          return ('0' + b.toString(16)).slice(-2);
        }).join('');
      }
    } catch (e) { /* fall through */ }
    return 'v-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 12);
  }

  function readVisitorId() {
    var id = null;
    try { id = window.localStorage.getItem(STORAGE_KEY); } catch (e) { /* ignore */ }
    if (!id || !/^[A-Za-z0-9_-]{8,64}$/.test(id)) {
      do {
        id = randomId();
      } while (!/^[A-Za-z0-9_-]{8,64}$/.test(id));
      try { window.localStorage.setItem(STORAGE_KEY, id); } catch (e) { /* ignore */ }
    }
    return id;
  }

  var visitorId = readVisitorId();

  function clamp(value, max) {
    if (!value) return '';
    value = String(value).replace(/[\u0000-\u001f\u007f]/g, ' ').replace(/\s+/g, ' ').trim();
    if (value.length > max) value = value.slice(0, max);
    return value;
  }

  function currentPath() {
    var path = location.pathname || '/';
    if (path.length > 255) path = path.slice(0, 255);
    return path;
  }

  function send() {
    timer = null;
    if (document.visibilityState === 'hidden') {
      pending = true;
      return;
    }
    var path = currentPath();
    if (path === lastSentPath) return;

    var payload = {
      path: path,
      title: clamp(document.title, 200),
      // SPA 站内跳转时记录上一页路径；首次访问保留外部来源 referrer
      referrer: clamp(lastKnownPath || document.referrer || '', 512),
      visitorId: visitorId
    };

    lastSentPath = path;
    lastKnownPath = path;
    pending = false;

    try {
      var request = fetch('/ganlive/api/visits', {
        method: 'POST',
        credentials: 'same-origin',
        keepalive: true,
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload)
      });
      if (request && typeof request.catch === 'function') request.catch(function () {});
    } catch (e) { /* ignore */ }
  }

  function schedule(delay) {
    if (timer) window.clearTimeout(timer);
    timer = window.setTimeout(send, typeof delay === 'number' ? delay : 280);
  }

  function onLocationChange() {
    // 等 SPA 路由把 document.title 更新后再取标题
    schedule(280);
  }

  var originalPush = history.pushState;
  if (typeof originalPush === 'function') {
    history.pushState = function () {
      var result = originalPush.apply(this, arguments);
      onLocationChange();
      return result;
    };
  }
  var originalReplace = history.replaceState;
  if (typeof originalReplace === 'function') {
    history.replaceState = function () {
      var result = originalReplace.apply(this, arguments);
      onLocationChange();
      return result;
    };
  }

  window.addEventListener('popstate', onLocationChange, true);
  window.addEventListener('hashchange', onLocationChange, true);
  window.addEventListener('pageshow', function (event) {
    if (event.persisted) schedule(280);
  });

  document.addEventListener('visibilitychange', function () {
    if (document.visibilityState === 'visible') schedule(100);
    else if (timer) {
      window.clearTimeout(timer);
      timer = null;
      pending = true;
    }
  });

  // 首次页面访问。若 hidden，等待切回可见时再上报。
  if (document.visibilityState === 'hidden') pending = true;
  else schedule(280);
})();
