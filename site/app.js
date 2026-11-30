(() => {
  const FEED = "/api/releases.json";
  const FORGEJO_FALLBACK =
    "https://git.anikitty.moe/api/v1/repos/anifuse/anifuse-android/releases?limit=40";
  const ACCOUNT_API = "https://account.anikitty.moe";
  const TOKEN_KEY = "anifuse_account_token";
  const USER_KEY = "anifuse_account_user";

  const stableBtn = document.getElementById("btn-stable");
  const stableMeta = document.getElementById("stable-meta");
  const devBtn = document.getElementById("btn-dev");
  const devMeta = document.getElementById("dev-meta");
  const buildList = document.getElementById("build-list");
  const buildStatus = document.getElementById("build-status");
  const tabs = document.querySelectorAll(".tab");
  const topbar = document.getElementById("topbar");
  const chatLog = document.getElementById("chat-log");
  const chatForm = document.getElementById("chat-form");
  const chatAuth = document.getElementById("chat-auth");
  const chatSend = document.getElementById("chat-send");
  const chatStatus = document.getElementById("chat-status");
  const chatWho = document.getElementById("chat-who");
  const chatBody = document.getElementById("chat-body");
  const chatSubmit = document.getElementById("chat-submit");

  let channel = "stable";
  let releases = [];
  let chatSocket = null;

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

  function fmtCount(n) {
    const v = Number(n);
    if (!Number.isFinite(v)) return "—";
    if (v >= 1_000_000) return `${(v / 1_000_000).toFixed(1)}M`;
    if (v >= 10_000) return `${Math.round(v / 1000)}k`;
    if (v >= 1000) return `${(v / 1000).toFixed(1)}k`;
    return String(Math.trunc(v));
  }

  async function loadStats() {
    try {
      const res = await fetch(`${ACCOUNT_API}/v1/stats`, {
        headers: { Accept: "application/json" },
      });
      if (!res.ok) throw new Error(String(res.status));
      const data = await res.json();
      const users = document.getElementById("stat-users");
      const active = document.getElementById("stat-active");
      const downloads = document.getElementById("stat-downloads");
      if (users) users.textContent = fmtCount(data.total_users);
      if (active) active.textContent = fmtCount(data.active_users_24h);
      if (downloads) downloads.textContent = fmtCount(data.total_downloads);
    } catch (_) {
      /* metrics stay as em dashes */
    }
  }

  function appendChat(msg) {
    if (!chatLog || !msg) return;
    const el = document.createElement("article");
    el.className = "chat-msg";
    const stamp = msg.created_at ? when(msg.created_at) : "";
    el.innerHTML =
      `<strong>@${escapeHtml(msg.username || "user")}</strong>` +
      (stamp ? ` <span>${escapeHtml(stamp)}</span>` : "") +
      `<p>${escapeHtml(msg.body || "")}</p>`;
    chatLog.appendChild(el);
    chatLog.scrollTop = chatLog.scrollHeight;
  }

  function escapeHtml(s) {
    return String(s)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;");
  }

  function session() {
    try {
      const token = localStorage.getItem(TOKEN_KEY) || "";
      const user = JSON.parse(localStorage.getItem(USER_KEY) || "null");
      return { token, user };
    } catch (_) {
      return { token: "", user: null };
    }
  }

  function setSession(token, user) {
    localStorage.setItem(TOKEN_KEY, token || "");
    localStorage.setItem(USER_KEY, JSON.stringify(user || null));
    paintChatAuth();
    connectChat();
  }

  function paintChatAuth() {
    const { token, user } = session();
    const signed = !!token && user && user.username;
    if (chatAuth) chatAuth.classList.toggle("is-hidden", signed);
    if (chatSend) chatSend.classList.toggle("is-hidden", !signed);
    if (chatBody) chatBody.disabled = !signed;
    if (chatSubmit) chatSubmit.disabled = !signed;
    if (chatWho) {
      chatWho.textContent = signed ? `Signed in as @${user.username}` : "";
    }
  }

  async function authRequest(path, body) {
    const res = await fetch(`${ACCOUNT_API}${path}`, {
      method: "POST",
      headers: {
        Accept: "application/json",
        "Content-Type": "application/json",
      },
      body: JSON.stringify(body),
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.error || `HTTP ${res.status}`);
    return data;
  }

  async function loadChatHistory() {
    if (!chatLog) return;
    chatLog.innerHTML = "";
    try {
      const res = await fetch(`${ACCOUNT_API}/v1/chat/history`, {
        headers: { Accept: "application/json" },
      });
      if (!res.ok) throw new Error(String(res.status));
      const data = await res.json();
      (data.messages || []).forEach(appendChat);
    } catch (_) {
      chatLog.innerHTML =
        '<p class="build-empty">Chat history unreachable right now.</p>';
    }
  }

  function connectChat() {
    const { token } = session();
    if (!token || typeof WebSocket === "undefined") return;
    if (chatSocket) {
      try {
        chatSocket.close();
      } catch (_) {}
      chatSocket = null;
    }
    const wsUrl = ACCOUNT_API.replace(/^http/, "ws") + `/v1/chat/ws?token=${encodeURIComponent(token)}`;
    try {
      chatSocket = new WebSocket(wsUrl);
      chatSocket.addEventListener("message", (ev) => {
        try {
          appendChat(JSON.parse(ev.data));
        } catch (_) {}
      });
    } catch (_) {}
  }

  document.getElementById("chat-login")?.addEventListener("click", async () => {
    const email = document.getElementById("chat-email")?.value || "";
    const password = document.getElementById("chat-password")?.value || "";
    if (chatStatus) chatStatus.textContent = "Signing in…";
    try {
      const data = await authRequest("/v1/login", { email, password });
      setSession(data.token, data.user);
      if (chatStatus) chatStatus.textContent = "";
    } catch (err) {
      if (chatStatus) chatStatus.textContent = err.message || "Sign-in failed";
    }
  });

  document.getElementById("chat-register")?.addEventListener("click", async () => {
    const email = document.getElementById("chat-email")?.value || "";
    const password = document.getElementById("chat-password")?.value || "";
    const username = document.getElementById("chat-username")?.value || "";
    if (chatStatus) chatStatus.textContent = "Creating…";
    try {
      const data = await authRequest("/v1/register", { email, username, password });
      setSession(data.token, data.user);
      if (chatStatus) chatStatus.textContent = "";
    } catch (err) {
      if (chatStatus) chatStatus.textContent = err.message || "Create failed";
    }
  });

  chatForm?.addEventListener("submit", (ev) => {
    ev.preventDefault();
    const body = (chatBody?.value || "").trim();
    if (!body || !chatSocket || chatSocket.readyState !== WebSocket.OPEN) return;
    chatSocket.send(JSON.stringify({ body }));
    if (chatBody) chatBody.value = "";
  });

  function pingDownload(btn) {
    btn?.addEventListener("click", () => {
      fetch(`${ACCOUNT_API}/v1/downloads/ping`, { method: "POST" }).catch(() => {});
    });
  }
  pingDownload(stableBtn);
  pingDownload(devBtn);

  loadFeed();
  loadStats();
  loadChatHistory();
  paintChatAuth();
  connectChat();
})();
