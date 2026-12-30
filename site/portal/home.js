/* =========================================================
   Gan · Services — 首页交互
   1. 原有的飘落花瓣（鼠标靠近会散开）
   2. 卡片内随鼠标移动的柔光反射
   ========================================================= */

(() => {
  "use strict";

  const reduceMotion = window.matchMedia("(prefers-reduced-motion: reduce)");

  /* ---------- 卡片柔光 ---------- */

  document.querySelectorAll(".service").forEach((card) => {
    const inner = card.querySelector(".service-inner");
    if (!inner) return;

    card.addEventListener("pointermove", (event) => {
      const rect = card.getBoundingClientRect();
      const x = Math.max(0, Math.min(100, ((event.clientX - rect.left) / rect.width) * 100));
      const y = Math.max(0, Math.min(100, ((event.clientY - rect.top) / rect.height) * 100));
      inner.style.setProperty("--mx", `${x.toFixed(1)}%`);
      inner.style.setProperty("--my", `${y.toFixed(1)}%`);
    });

    card.addEventListener("pointerleave", () => {
      inner.style.removeProperty("--mx");
      inner.style.removeProperty("--my");
    });
  });

  /* ---------- 花瓣 ---------- */

  const canvas = document.getElementById("petals");
  if (!canvas) return;

  const ctx = canvas.getContext("2d");
  if (!ctx) return;

  const COLORS = [
    "rgba(244, 114, 182, ",
    "rgba(251, 146, 176, ",
    "rgba(255, 168, 156, ",
    "rgba(196, 181, 253, ",
    "rgba(255, 255, 255, "
  ];

  let width = 0;
  let height = 0;
  let petals = [];

  const mouse = {
    x: -1000,
    y: -1000,
    lastX: -1000,
    lastY: -1000,
    vx: 0,
    vy: 0
  };

  const random = (min, max) => Math.random() * (max - min) + min;

  const getPetalCount = () => {
    const area = window.innerWidth * window.innerHeight;
    return Math.min(56, Math.max(24, Math.floor(area / 19000)));
  };

  function createPetal(initial = false) {
    return {
      x: random(0, width),
      y: initial ? random(-height, height) : random(-80, -20),
      size: random(5, 10.5),
      speed: random(0.3, 0.82),
      drift: random(0.3, 0.9),
      angle: random(0, Math.PI * 2),
      rotation: random(-0.025, 0.025),
      phase: random(0, Math.PI * 2),
      opacity: random(0.36, 0.7),
      color: COLORS[Math.floor(Math.random() * COLORS.length)],
      vx: 0,
      vy: 0
    };
  }

  function resizeCanvas() {
    const dpr = Math.min(window.devicePixelRatio || 1, 2);
    width = window.innerWidth;
    height = window.innerHeight;

    canvas.width = Math.round(width * dpr);
    canvas.height = Math.round(height * dpr);
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);

    const target = getPetalCount();
    if (petals.length === 0) {
      petals = Array.from({ length: target }, () => createPetal(true));
      return;
    }

    while (petals.length < target) petals.push(createPetal(true));
    while (petals.length > target) petals.pop();

    for (const petal of petals) {
      if (petal.x > width + 50) petal.x = random(0, width);
      if (petal.y > height + 40) {
        Object.assign(petal, createPetal(false));
        petal.y = random(-40, height);
      }
    }
  }

  function drawPetal(petal) {
    ctx.save();
    ctx.translate(petal.x, petal.y);
    ctx.rotate(petal.angle);

    const s = petal.size;
    ctx.beginPath();
    ctx.moveTo(0, -s);
    ctx.bezierCurveTo(s * 1.15, -s * 0.65, s * 1.15, s * 0.55, 0, s);
    ctx.bezierCurveTo(-s * 1.15, s * 0.55, -s * 1.15, -s * 0.65, 0, -s);
    ctx.closePath();

    const gradient = ctx.createLinearGradient(-s, -s, s, s);
    gradient.addColorStop(0, petal.color + petal.opacity + ")");
    gradient.addColorStop(1, petal.color + "0.06)");
    ctx.fillStyle = gradient;
    ctx.fill();

    ctx.beginPath();
    ctx.arc(-s * 0.2, -s * 0.2, s * 0.15, 0, Math.PI * 2);
    ctx.fillStyle = "rgba(255, 255, 255, 0.34)";
    ctx.fill();

    ctx.restore();
  }

  function updatePetal(petal) {
    petal.y += petal.speed;
    petal.x += Math.sin(petal.y * 0.008 + petal.phase) * petal.drift * 0.25;
    petal.angle += petal.rotation;

    const dx = petal.x - mouse.x;
    const dy = petal.y - mouse.y;
    const distance = Math.sqrt(dx * dx + dy * dy);
    const radius = 125;

    if (distance < radius && distance > 0) {
      const force = Math.pow(1 - distance / radius, 2);
      const nx = dx / distance;
      const ny = dy / distance;
      const mouseForce = Math.min(2.5, Math.sqrt(mouse.vx * mouse.vx + mouse.vy * mouse.vy) / 10);

      petal.vx += nx * force * (1.8 + mouseForce);
      petal.vy += ny * force * (1.8 + mouseForce);
    }

    petal.x += petal.vx;
    petal.y += petal.vy;
    petal.vx *= 0.94;
    petal.vy *= 0.94;

    if (petal.x < -50) petal.x = width + 30;
    if (petal.x > width + 50) petal.x = -30;

    if (petal.y > height + 40) {
      Object.assign(petal, createPetal(false));
    }
  }

  function drawScene() {
    ctx.clearRect(0, 0, width, height);
    for (const petal of petals) drawPetal(petal);
  }

  function animate() {
    drawScene();

    for (const petal of petals) updatePetal(petal);

    mouse.vx *= 0.85;
    mouse.vy *= 0.85;

    if (!reduceMotion.matches) requestAnimationFrame(animate);
  }

  window.addEventListener("mousemove", (event) => {
    const x = event.clientX;
    const y = event.clientY;

    mouse.vx = x - mouse.lastX;
    mouse.vy = y - mouse.lastY;
    mouse.lastX = x;
    mouse.lastY = y;
    mouse.x = x;
    mouse.y = y;
  });

  window.addEventListener("mouseleave", () => {
    mouse.x = -1000;
    mouse.y = -1000;
    mouse.lastX = -1000;
    mouse.lastY = -1000;
  });

  let resizeTimer = 0;
  window.addEventListener("resize", () => {
    window.clearTimeout(resizeTimer);
    resizeTimer = window.setTimeout(() => {
      resizeCanvas();
      drawScene();
    }, 120);
  });

  reduceMotion.addEventListener?.("change", () => {
    if (!reduceMotion.matches) requestAnimationFrame(animate);
    else drawScene();
  });

  resizeCanvas();
  if (reduceMotion.matches) drawScene();
  else requestAnimationFrame(animate);
})();
