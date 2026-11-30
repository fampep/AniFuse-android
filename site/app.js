(() => {
  const FEED = "/api/releases.json";
  const FORGEJO_FALLBACK =
    "https://git.anikitty.moe/api/v1/repos/anifuse/anifuse-android/releases?limit=40";

  const stableBtn = document.getElementById("btn-stable");
  const stableMeta = document.getElementById("stable-meta");
  const devBtn = document.getElementById("btn-dev");
  const devMeta = document.getElementById("dev-meta");
  const buildList = document.getElementById("build-list");
  const buildStatus = document.getElementById("build-status");
  const tabs = document.querySelectorAll(".tab");
  const topbar = document.getElementById("topbar");

  let channel = "stable";
  let releases = [];

  function apkOf(release) {
    const assets = release.assets || [];
    return (
      assets.find((a) => /\.apk$/i.test(a.name || "") && /anifuse/i.test(a.name || "")) ||
      assets.find((a) => /\.apk$/i.test(a.name || ""))
    );
  }

  function isDev(release) {
    return !!release.prerelease;
  }

  function isRollingAlias(release) {
    return String(release.tag_name || "").toLowerCase() === "dev";
  }

  function numbered(release) {
    const tag = String(release.tag_name || "").replace(/^v/i, "");
    if (!tag || tag.toLowerCase() === "dev") return false;
    return /^\d+(\.\d+)*([bB]\d+)?$/.test(tag);
  }

  function when(iso) {
    if (!iso) return "";
    const d = new Date(iso);
    if (Number.isNaN(d.getTime())) return iso;
    return d.toLocaleDateString(undefined, {
      year: "numeric",
      month: "short",
      day: "numeric",
    });
  }

  function bytes(n) {
    const v = Number(n);
    if (!Number.isFinite(v) || v <= 0) return "";
    if (v < 1024 * 1024) return `${Math.round(v / 1024)} KB`;
    return `${(v / (1024 * 1024)).toFixed(1)} MB`;
  }

  function cleanNotes(body) {
    let text = String(body || "").trim();
    if (!text) return "";
    // Drop callout banners; keep What's new + Full Changelog commit list.
    text = text.replace(/(?:^|\n)> \[!\w+\][\s\S]*?(?=\n(?!>)|$)/g, "");
    text = text.replace(/^>\s?/gm, "");
    text = text.replace(/\r\n/g, "\n");
    return text.trim();
  }

  function notesHtml(body) {
    const text = cleanNotes(body);
    if (!text) return '<p class="notes-empty">No release notes.</p>';
    const esc = text
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;");
    return `<pre class="notes">${esc}</pre>`;
  }

  function latestStable() {
    return releases.find((r) => !r.draft && !isDev(r) && numbered(r) && apkOf(r));
  }

  function latestNumberedDev() {
    return releases
      .filter((r) => !r.draft && isDev(r) && numbered(r) && apkOf(r))
      .sort((a, b) => String(b.published_at).localeCompare(String(a.published_at)))[0];
  }

  function rollingDev() {
    return (
      releases.find((r) => !r.draft && isRollingAlias(r) && apkOf(r)) ||
      latestNumberedDev()
    );
  }

  function wireHero() {
    const stable = latestStable();
    const rolling = rollingDev();
    const numberedDev = latestNumberedDev();
    const primary = stable || numberedDev;

    if (primary && stableBtn) {
      const apk = apkOf(primary);
      if (apk?.browser_download_url) stableBtn.href = apk.browser_download_url;
      const label = stableBtn.querySelector(".btn-label");
      if (label) {
        label.textContent = stable ? "Download stable" : "Download latest";
      }
      if (stableMeta) stableMeta.textContent = primary.tag_name || "APK";
    }

    if (rolling && devBtn) {
      const apk = apkOf(rolling);
      if (apk?.browser_download_url) devBtn.href = apk.browser_download_url;
      if (devMeta) {
        devMeta.textContent = isRollingAlias(rolling)
          ? numberedDev?.tag_name || "rolling"
          : rolling.tag_name || "can break";
      }
    }
  }

  function filtered() {
    const withApk = releases.filter((r) => !r.draft && apkOf(r));
    if (channel === "dev") {
      const numberedDevs = withApk
        .filter((r) => isDev(r) && numbered(r))
        .sort((a, b) => String(b.published_at).localeCompare(String(a.published_at)));
      if (numberedDevs.length) return numberedDevs;
      return withApk.filter((r) => isRollingAlias(r));
    }
    return withApk
      .filter((r) => !isDev(r) && numbered(r))
      .sort((a, b) => String(b.published_at).localeCompare(String(a.published_at)));
  }

  function renderBuilds() {
    const rows = filtered();
    if (!buildList) return;
    if (!rows.length) {
      if (channel === "stable") {
        const devCount = releases.filter(
          (r) => !r.draft && isDev(r) && numbered(r) && apkOf(r)
        ).length;
        buildList.innerHTML = devCount
          ? `<p class="build-empty">No stable cut yet. <a href="#builds" data-switch-dev>Open Dev</a> for numbered prereleases (${devCount}).</p>`
          : '<p class="build-empty">No published builds yet.</p>';
        if (buildStatus) buildStatus.textContent = "Waiting on a stable cut.";
        buildList.querySelector("[data-switch-dev]")?.addEventListener("click", (e) => {
          e.preventDefault();
          switchChannel("dev");
        });
      } else {
        buildList.innerHTML =
          '<p class="build-empty">No published builds on this channel yet.</p>';
        if (buildStatus) buildStatus.textContent = "Waiting on a dev cut.";
      }
      return;
    }
    if (buildStatus) {
      buildStatus.textContent = `${rows.length} ${channel} build${rows.length === 1 ? "" : "s"}`;
    }
    buildList.innerHTML = rows
      .map((r, i) => {
        const apk = apkOf(r);
        const open = i === 0 ? " is-open" : "";
        const size = bytes(apk?.size);
        return `
<article class="build-row${open}" data-tag="${r.tag_name}">
  <button type="button" class="build-head" aria-expanded="${i === 0}">
    <span class="build-tag">${r.name || r.tag_name}</span>
    <span class="build-meta">
      <span class="chip">${isDev(r) ? "dev" : "stable"}</span>
      <time datetime="${r.published_at || ""}">${when(r.published_at)}</time>
    </span>
  </button>
  <div class="build-body">
    ${notesHtml(r.body)}
    <div class="build-actions">
      <a class="btn solid sm" href="${apk.browser_download_url}">Download APK</a>
      <a class="btn ghost sm" href="${r.html_url || "https://git.anikitty.moe/anifuse/anifuse-android/releases"}" rel="noopener">Forgejo</a>
      ${size ? `<span class="build-size">${size}</span>` : ""}
    </div>
  </div>
</article>`;
      })
      .join("");

    buildList.querySelectorAll(".build-head").forEach((btn) => {
      btn.addEventListener("click", () => {
        const row = btn.closest(".build-row");
        const open = row.classList.toggle("is-open");
        btn.setAttribute("aria-expanded", open ? "true" : "false");
      });
    });
  }

  function switchChannel(next) {
    channel = next;
    tabs.forEach((t) => {
      const on = (t.dataset.channel || "") === channel;
      t.classList.toggle("is-on", on);
      t.setAttribute("aria-selected", on ? "true" : "false");
    });
    renderBuilds();
  }

  async function loadFeed() {
    const tryUrl = async (url) => {
      const res = await fetch(url, { headers: { Accept: "application/json" } });
      if (!res.ok) throw new Error(String(res.status));
      return res.json();
    };
    try {
      releases = await tryUrl(FEED);
    } catch (_) {
      try {
        releases = await tryUrl(FORGEJO_FALLBACK);
      } catch (err) {
        if (buildStatus) buildStatus.textContent = "Could not load releases.";
        if (buildList) {
          buildList.innerHTML =
            '<p class="build-empty">Release feed unreachable. Try Forgejo directly.</p>';
        }
        return;
      }
    }
    if (!Array.isArray(releases)) releases = [];
    wireHero();
    if (!latestStable() && latestNumberedDev()) {
      switchChannel("dev");
    } else {
      renderBuilds();
    }
  }

  tabs.forEach((tab) => {
    tab.addEventListener("click", () => {
      switchChannel(tab.dataset.channel || "stable");
    });
  });

  const reveal = document.querySelectorAll(".film figure, .feature-shot");
  if ("IntersectionObserver" in window) {
    const io = new IntersectionObserver(
      (entries) => {
        entries.forEach((e) => {
          if (e.isIntersecting) {
            e.target.classList.add("is-in");
            io.unobserve(e.target);
          }
        });
      },
      { threshold: 0.12, rootMargin: "0px 0px -6% 0px" }
    );
    reveal.forEach((s) => io.observe(s));
  } else {
    reveal.forEach((s) => s.classList.add("is-in"));
  }

  if (topbar) {
    const onScroll = () => {
      topbar.classList.toggle("is-scrolled", window.scrollY > 16);
    };
    onScroll();
    window.addEventListener("scroll", onScroll, { passive: true });
  }

  loadFeed();
})();
