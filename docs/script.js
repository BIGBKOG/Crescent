(() => {
  // 1. Auto-resolve GitHub repository URLs when deployed on *.github.io
  const resolveGitHubUrls = () => {
    const host = window.location.hostname;
    if (!host.endsWith(".github.io")) return;
    const owner = host.replace(/\.github\.io$/, "");
    const parts = window.location.pathname.split("/").filter(Boolean);
    const repo = parts.length > 0 ? parts[0] : `${owner}.github.io`;
    const base = `https://github.com/${owner}/${repo}`;

    const map = {
      repo: base,
      releases: `${base}/releases`,
      actions: `${base}/actions`,
    };

    document.querySelectorAll("[data-gh-link]").forEach((el) => {
      const key = el.getAttribute("data-gh-link");
      if (map[key]) {
        el.setAttribute("href", map[key]);
        el.setAttribute("target", "_blank");
        el.setAttribute("rel", "noopener noreferrer");
      }
    });
  };
  resolveGitHubUrls();

  // 2. Mobile navigation menu
  const navToggle = document.querySelector(".nav-toggle");
  const navLinks = document.querySelector("#nav-links");
  if (navToggle && navLinks) {
    navToggle.addEventListener("click", () => {
      const open = navLinks.classList.toggle("is-open");
      navToggle.setAttribute("aria-expanded", String(open));
    });
    navLinks.querySelectorAll("a").forEach((link) => {
      link.addEventListener("click", () => {
        navLinks.classList.remove("is-open");
        navToggle.setAttribute("aria-expanded", "false");
      });
    });
  }

  // 3. Hero phone switcher (Crescent <-> Skylight)
  const switchBtns = document.querySelectorAll(".switch-btn");
  const phoneViews = {
    crescent: document.getElementById("phone-crescent"),
    skylight: document.getElementById("phone-skylight"),
  };

  switchBtns.forEach((btn) => {
    btn.addEventListener("click", () => {
      const target = btn.dataset.preview;
      switchBtns.forEach((b) => {
        const active = b === btn;
        b.classList.toggle("is-active", active);
        b.setAttribute("aria-selected", String(active));
      });
      Object.entries(phoneViews).forEach(([key, panel]) => {
        if (!panel) return;
        const active = key === target;
        panel.hidden = !active;
        requestAnimationFrame(() => panel.classList.toggle("is-active", active));
      });
    });
  });

  // 4. Subtle pointer tilt physics on the phone preview
  const phoneFrame = document.getElementById("phone-frame");
  const reduceMotion = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  if (phoneFrame && !reduceMotion) {
    phoneFrame.addEventListener("pointermove", (e) => {
      const rect = phoneFrame.getBoundingClientRect();
      const px = (e.clientX - rect.left) / rect.width;
      const py = (e.clientY - rect.top) / rect.height;
      const ry = (px - 0.5) * 14;
      const rx = (0.5 - py) * 10;
      phoneFrame.style.transform = `perspective(900px) rotateX(${rx.toFixed(2)}deg) rotateY(${ry.toFixed(2)}deg)`;
      phoneFrame.style.setProperty("--sheen-x", `${(px * 100).toFixed(1)}%`);
      phoneFrame.style.setProperty("--sheen-y", `${(py * 100).toFixed(1)}%`);
    });
    phoneFrame.addEventListener("pointerleave", () => {
      phoneFrame.style.transform = "perspective(900px) rotateX(0deg) rotateY(0deg)";
    });
  }

  // 5. Crescent interactive mini grid + live settings playground
  const sampleApps = [
    { name: "Skylight", img: "assets/skylight-icon.jpg" },
    { name: "Messages", bg: "linear-gradient(135deg,#47d17c,#169c5b)", svg: '<path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/>' },
    { name: "Camera", bg: "linear-gradient(135deg,#8aa4c2,#3d4f66)", svg: '<path d="M23 19a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4l2-3h6l2 3h4a2 2 0 0 1 2 2z"/><circle cx="12" cy="13" r="4"/>' },
    { name: "Music", bg: "linear-gradient(135deg,#ff7aa8,#d93870)", svg: '<path d="M9 18V5l12-2v13"/><circle cx="6" cy="18" r="3"/><circle cx="18" cy="16" r="3"/>' },
    { name: "Mail", bg: "linear-gradient(135deg,#5da9ff,#2666e5)", svg: '<rect width="20" height="16" x="2" y="4" rx="2"/><path d="m22 7-8.97 5.7a1.94 1.94 0 0 1-2.06 0L2 7"/>' },
    { name: "Photos", bg: "linear-gradient(135deg,#ffcb6b,#f07f3c)", svg: '<rect width="18" height="18" x="3" y="3" rx="2"/><circle cx="9" cy="9" r="2"/><path d="m21 15-3.09-3.09a2 2 0 0 0-2.82 0L6 21"/>' },
    { name: "Maps", bg: "linear-gradient(135deg,#66e3c4,#189f87)", svg: '<path d="M20 10c0 6-8 12-8 12s-8-6-8-12a8 8 0 0 1 16 0Z"/><circle cx="12" cy="10" r="3"/>' },
    { name: "Calendar", bg: "linear-gradient(135deg,#8ea3ff,#5061e5)", svg: '<rect width="18" height="18" x="3" y="4" rx="2"/><line x1="16" x2="16" y1="2" y2="6"/><line x1="8" x2="8" y1="2" y2="6"/><line x1="3" x2="21" y1="10" y2="10"/>' },
    { name: "Notes", bg: "linear-gradient(135deg,#ffd670,#e0a124)", svg: '<path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><path d="M14 2v6h6"/>' },
    { name: "Files", bg: "linear-gradient(135deg,#76d8ff,#2a8be0)", svg: '<path d="M22 19a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h5l2 3h9a2 2 0 0 1 2 2z"/>' },
    { name: "Clock", bg: "linear-gradient(135deg,#a391ff,#664ee0)", svg: '<circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/>' },
    { name: "Browser", bg: "linear-gradient(135deg,#66baff,#2573f0)", svg: '<circle cx="12" cy="12" r="10"/><path d="M2 12h20"/><path d="M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z"/>' },
    { name: "Books", bg: "linear-gradient(135deg,#ff9a76,#d6563b)", svg: '<path d="M4 19.5v-15A2.5 2.5 0 0 1 6.5 2H20v20H6.5a2.5 2.5 0 0 1 0-5H20"/>' },
    { name: "Health", bg: "linear-gradient(135deg,#ff738f,#d42c54)", svg: '<path d="M19 14c1.49-1.46 3-3.21 3-5.5A5.5 5.5 0 0 0 16.5 3c-1.76 0-3 .5-4.5 2-1.5-1.5-2.74-2-4.5-2A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4.05 3 5.5l7 7Z"/>' },
    { name: "Wallet", bg: "linear-gradient(135deg,#6be0a6,#209c6f)", svg: '<path d="M21 12V7H5a2 2 0 0 1 0-4h14v4"/><path d="M3 5v14a2 2 0 0 0 2 2h16v-5"/>' },
    { name: "Radio", bg: "linear-gradient(135deg,#c996ff,#8149db)", svg: '<path d="M4.9 19.1C1 15.2 1 8.8 4.9 4.9"/><path d="M7.8 16.2c-2.3-2.3-2.3-6.1 0-8.5"/><circle cx="12" cy="12" r="2"/>' },
    { name: "Home", bg: "linear-gradient(135deg,#76d2ff,#3f78e0)", svg: '<path d="m3 9 9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/>' },
    { name: "Phone", bg: "linear-gradient(135deg,#52e093,#179e5f)", svg: '<path d="M22 16.92v3a2 2 0 0 1-2.18 2 19.8 19.8 0 0 1-8.63-3.07 19.5 19.5 0 0 1-6-6 19.8 19.8 0 0 1-3.07-8.67A2 2 0 0 1 4.11 2h3a2 2 0 0 1 2 1.72"/>' },
    { name: "Drive", bg: "linear-gradient(135deg,#7fc6ff,#3a6cf4)", svg: '<path d="M12 2 2 7l10 5 10-5-10-5z"/><path d="m2 17 10 5 10-5"/>' },
    { name: "Calc", bg: "linear-gradient(135deg,#97a7bf,#4a5970)", svg: '<rect width="16" height="20" x="4" y="2" rx="2"/><line x1="8" x2="16" y1="6" y2="6"/>' },
  ];

  const appGridEl = document.getElementById("preview-app-grid");
  const rootStyle = document.documentElement.style;
  const ctrlCols = document.getElementById("ctrl-cols");
  const ctrlRows = document.getElementById("ctrl-rows");
  const ctrlBlur = document.getElementById("ctrl-blur");
  const ctrlRadius = document.getElementById("ctrl-radius");
  const ctrlDim = document.getElementById("ctrl-dim");
  const ctrlClock = document.getElementById("ctrl-clock");
  const ctrlLabels = document.getElementById("ctrl-labels");
  const ctrlReset = document.getElementById("ctrl-reset");
  const topClockEl = document.getElementById("preview-top-clock");

  const renderGrid = (cols, rows) => {
    if (!appGridEl) return;
    const count = Math.min(cols * rows, sampleApps.length);
    const items = sampleApps.slice(0, count).map((app) => {
      const iconInner = app.img
        ? `<img src="${app.img}" alt="${app.name}" />`
        : `<svg viewBox="0 0 24 24" fill="none" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${app.svg}</svg>`;
      return `
        <div class="mini-app">
          <div class="mini-app-icon" style="--app-bg:${app.bg || "transparent"}">${iconInner}</div>
          <span class="mini-app-label">${app.name}</span>
        </div>`;
    });
    appGridEl.innerHTML = items.join("");
  };

  const applyPlayground = () => {
    const cols = Number(ctrlCols.value);
    const rows = Number(ctrlRows.value);
    const blur = Number(ctrlBlur.value);
    const radius = Number(ctrlRadius.value);
    const dim = Number(ctrlDim.value);

    rootStyle.setProperty("--pg-cols", String(cols));
    rootStyle.setProperty("--pg-rows", String(rows));
    rootStyle.setProperty("--pg-blur", `${blur}px`);
    rootStyle.setProperty("--pg-radius", `${radius}px`);
    rootStyle.setProperty("--pg-dim", String(dim / 100));

    document.getElementById("val-cols").textContent = String(cols);
    document.getElementById("val-rows").textContent = String(rows);
    document.getElementById("val-blur").textContent = `${blur} dp`;
    document.getElementById("val-radius").textContent = `${radius} dp`;
    document.getElementById("val-dim").textContent = `${dim}%`;

    topClockEl?.classList.toggle("is-hidden", !ctrlClock.checked);
    appGridEl?.classList.toggle("hide-labels", !ctrlLabels.checked);
    renderGrid(cols, rows);
  };

  if (ctrlCols) {
    [ctrlCols, ctrlRows, ctrlBlur, ctrlRadius, ctrlDim, ctrlClock, ctrlLabels].forEach((el) => {
      el.addEventListener("input", applyPlayground);
      el.addEventListener("change", applyPlayground);
    });
    ctrlReset?.addEventListener("click", () => {
      ctrlCols.value = "5";
      ctrlRows.value = "4";
      ctrlBlur.value = "18";
      ctrlRadius.value = "22";
      ctrlDim.value = "15";
      ctrlClock.checked = true;
      ctrlLabels.checked = true;
      applyPlayground();
    });
    applyPlayground();
  }

  // 6. Crescent 4-tab settings showcase
  const tabBtns = document.querySelectorAll(".tab-btn");
  const tabPanes = document.querySelectorAll(".tab-pane");
  tabBtns.forEach((btn) => {
    btn.addEventListener("click", () => {
      const target = btn.dataset.tab;
      tabBtns.forEach((b) => {
        const active = b === btn;
        b.classList.toggle("is-active", active);
        b.setAttribute("aria-selected", String(active));
      });
      tabPanes.forEach((pane) => {
        const active = pane.dataset.pane === target;
        pane.hidden = !active;
        pane.classList.toggle("is-active", active);
      });
    });
  });

  // 7. Skylight 10 metrics explorer
  const metricDetails = {
    aqi: {
      title: "Air Quality",
      desc: "Displays US AQI score, category, tailored advice, and live pollutant breakdowns including PM2.5, PM10, Ozone (O₃), NO₂, SO₂, and CO.",
    },
    uv: {
      title: "UV Index",
      desc: "Tracks current and daily peak UV exposure so you can plan outdoor time and sun protection confidently.",
    },
    sun: {
      title: "Sunrise & Sunset",
      desc: "Shows formatted sunrise and sunset times alongside total daylight duration for the selected city.",
    },
    wind: {
      title: "Wind",
      desc: "Live speed, gusts, and 8-point compass direction (N–NW) with instant switching between mph and km/h.",
    },
    precip: {
      title: "Precipitation",
      desc: "Hourly rain probability and cumulative rainfall totals formatted cleanly in inches or millimeters.",
    },
    feels: {
      title: "Feels Like",
      desc: "Apparent temperature factoring in wind chill and humidity, with daily low-to-high range.",
    },
    humidity: {
      title: "Humidity",
      desc: "Current and average relative humidity percentage paired with dew point and cloud cover context.",
    },
    visibility: {
      title: "Visibility",
      desc: "Horizontal viewing distance automatically converted to miles or kilometers based on your unit preference.",
    },
    pressure: {
      title: "Pressure",
      desc: "Barometric pressure in inHg or hPa along with trend direction and daily min/max span.",
    },
    moon: {
      title: "Moon Phase",
      desc: "Current lunar phase name, illumination percentage, and countdown days to the next full and new moon.",
    },
  };

  const metricBtns = document.querySelectorAll(".metric-btn");
  const metricTitle = document.getElementById("metric-title");
  const metricDesc = document.getElementById("metric-desc");
  metricBtns.forEach((btn) => {
    btn.addEventListener("click", () => {
      const info = metricDetails[btn.dataset.metric];
      if (!info) return;
      metricBtns.forEach((b) => {
        const active = b === btn;
        b.classList.toggle("is-active", active);
        b.setAttribute("aria-selected", String(active));
      });
      if (metricTitle) metricTitle.textContent = info.title;
      if (metricDesc) metricDesc.textContent = info.desc;
    });
  });

  // 8. Copy local build commands
  document.querySelectorAll(".copy-btn").forEach((btn) => {
    btn.addEventListener("click", async () => {
      const target = document.getElementById(btn.dataset.copyTarget);
      if (!target) return;
      try {
        await navigator.clipboard.writeText(target.innerText.trim());
        const prev = btn.textContent;
        btn.textContent = "Copied!";
        setTimeout(() => {
          btn.textContent = prev;
        }, 1600);
      } catch {
        btn.textContent = "Select & Copy";
      }
    });
  });

  // 9. Smooth scroll-reveal animations
  const reveals = document.querySelectorAll(".reveal");
  if ("IntersectionObserver" in window && !reduceMotion) {
    const observer = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (entry.isIntersecting) {
            entry.target.classList.add("is-visible");
            observer.unobserve(entry.target);
          }
        });
      },
      { threshold: 0.12 }
    );
    reveals.forEach((el) => observer.observe(el));
  } else {
    reveals.forEach((el) => el.classList.add("is-visible"));
  }
})();
