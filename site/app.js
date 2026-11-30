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
        label.textContent = stable ? "Get AniFuse" : "Get latest";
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

  const reveal = document.querySelectorAll(".rail-card, .why-card, .stat");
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

  const profileShell = document.getElementById("profile-shell");
  const profileBanner = document.getElementById("profile-banner");
  const profileAvatar = document.getElementById("profile-avatar");
  const profileName = document.getElementById("profile-name");
  const profileBio = document.getElementById("profile-bio");
  const profileBioInput = document.getElementById("profile-bio-input");
  const profileStatus = document.getElementById("profile-status");
  const chatGifBtn = document.getElementById("chat-gif-btn");
  const chatPendingGif = document.getElementById("chat-pending-gif");
  const commentPendingGif = document.getElementById("comment-pending-gif");
  const commentsLog = document.getElementById("comments-log");
  const commentBody = document.getElementById("comment-body");
  const commentStatus = document.getElementById("comment-status");
  const gifDialog = document.getElementById("gif-dialog");
  const gifGrid = document.getElementById("gif-grid");
  const gifQuery = document.getElementById("gif-query");
  const DEMO_ANILIST_ID = 1;

  let pendingChatGif = "";
  let pendingCommentGif = "";
  let gifTarget = "chat"; // chat | comment | avatar | banner

  function escapeHtml(s) {
    return String(s)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;");
  }

  function escapeAttr(s) {
    return escapeHtml(s).replace(/'/g, "&#39;");
  }

  function avatarMarkup(url, username) {
    const letter = String(username || "?").slice(0, 1).toUpperCase();
    if (url) {
      return `<img class="chat-msg-avatar" src="${escapeAttr(url)}" alt="" loading="lazy">`;
    }
    return `<div class="chat-msg-avatar is-empty" aria-hidden="true">${escapeHtml(letter)}</div>`;
  }

  function appendChat(msg) {
    if (!chatLog || !msg) return;
    const el = document.createElement("article");
    el.className = "chat-msg";
    const stamp = msg.created_at ? when(msg.created_at) : "";
    const gif = msg.gif_url
      ? `<img class="chat-msg-gif" src="${escapeAttr(msg.gif_url)}" alt="GIF" loading="lazy">`
      : "";
    const body = msg.body ? `<p>${escapeHtml(msg.body)}</p>` : "";
    el.innerHTML =
      avatarMarkup(msg.avatar_url, msg.username) +
      `<div class="chat-msg-main">` +
      `<strong>@${escapeHtml(msg.username || "user")}</strong>` +
      (stamp ? ` <span>${escapeHtml(stamp)}</span>` : "") +
      body +
      gif +
      `</div>`;
    chatLog.appendChild(el);
    chatLog.scrollTop = chatLog.scrollHeight;
  }

  function appendComment(c) {
    if (!commentsLog || !c) return;
    const el = document.createElement("article");
    el.className = "chat-msg";
    const stamp = c.created_at ? when(c.created_at) : "";
    const gif = c.gif_url
      ? `<img class="chat-msg-gif" src="${escapeAttr(c.gif_url)}" alt="GIF" loading="lazy">`
      : "";
    const body = c.body ? `<p>${escapeHtml(c.body)}</p>` : "";
    el.innerHTML =
      avatarMarkup(c.avatar_url, c.username) +
      `<div class="chat-msg-main">` +
      `<strong>@${escapeHtml(c.username || "user")}</strong>` +
      (stamp ? ` <span>${escapeHtml(stamp)}</span>` : "") +
      body +
      gif +
      `</div>`;
    commentsLog.appendChild(el);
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
    paintProfile();
    connectChat();
  }

  function paintProfile() {
    const { token, user } = session();
    const signed = !!token && user && user.username;
    if (profileShell) profileShell.classList.toggle("is-hidden", !signed);
    if (!signed || !user) return;
    if (profileName) profileName.textContent = `@${user.username}`;
    if (profileBio) profileBio.textContent = user.bio || "No bio yet.";
    if (profileBioInput) profileBioInput.value = user.bio || "";
    if (profileAvatar) {
      profileAvatar.src = user.avatar_url || "";
      profileAvatar.style.visibility = user.avatar_url ? "visible" : "hidden";
    }
    if (profileBanner) {
      profileBanner.style.backgroundImage = user.banner_url
        ? `url("${user.banner_url.replace(/"/g, "")}")`
        : "";
    }
  }

  function paintChatAuth() {
    const { token, user } = session();
    const signed = !!token && user && user.username;
    if (chatAuth) chatAuth.classList.toggle("is-hidden", signed);
    if (chatSend) chatSend.classList.toggle("is-hidden", !signed);
    if (chatBody) chatBody.disabled = !signed;
    if (chatSubmit) chatSubmit.disabled = !signed;
    if (chatGifBtn) chatGifBtn.disabled = !signed;
    if (chatWho) {
      chatWho.textContent = signed ? `Signed in as @${user.username}` : "";
    }
  }

  function paintPending(el, url, clearFn) {
    if (!el) return;
    if (!url) {
      el.classList.add("is-hidden");
      el.innerHTML = "";
      return;
    }
    el.classList.remove("is-hidden");
    el.innerHTML =
      `<img src="${escapeAttr(url)}" alt="Selected GIF">` +
      `<button type="button" class="btn ghost sm" data-clear>×</button>`;
    el.querySelector("[data-clear]")?.addEventListener("click", clearFn);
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

  async function patchProfile(fields) {
    const { token } = session();
    if (!token) throw new Error("Sign in first");
    const res = await fetch(`${ACCOUNT_API}/v1/me`, {
      method: "PATCH",
      headers: {
        Accept: "application/json",
        "Content-Type": "application/json",
        Authorization: `Bearer ${token}`,
      },
      body: JSON.stringify(fields),
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.error || `HTTP ${res.status}`);
    setSession(token, data.user);
    return data.user;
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

  async function loadComments() {
    if (!commentsLog) return;
    commentsLog.innerHTML = "";
    try {
      const res = await fetch(
        `${ACCOUNT_API}/v1/comments?anilist_id=${DEMO_ANILIST_ID}`,
        { headers: { Accept: "application/json" } }
      );
      if (!res.ok) throw new Error(String(res.status));
      const data = await res.json();
      (data.comments || []).forEach(appendComment);
      if (!(data.comments || []).length) {
        commentsLog.innerHTML =
          '<p class="build-empty">No comments yet — be first.</p>';
      }
    } catch (_) {
      commentsLog.innerHTML =
        '<p class="build-empty">Comments unreachable right now.</p>';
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
    const wsUrl =
      ACCOUNT_API.replace(/^http/, "ws") +
      `/v1/chat/ws?token=${encodeURIComponent(token)}`;
    try {
      chatSocket = new WebSocket(wsUrl);
      chatSocket.addEventListener("message", (ev) => {
        try {
          appendChat(JSON.parse(ev.data));
        } catch (_) {}
      });
    } catch (_) {}
  }

  let klipyKey = "";

  async function ensureKlipy() {
    if (klipyKey) return klipyKey;
    const res = await fetch(`${ACCOUNT_API}/v1/gifs/config`, {
      headers: { Accept: "application/json" },
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok || !data.app_key) {
      throw new Error(data.error || "KLIPY not configured");
    }
    klipyKey = String(data.app_key);
    return klipyKey;
  }

  function parseKlipyClient(raw) {
    const rows = raw?.data?.data || raw?.data || [];
    if (!Array.isArray(rows)) return [];
    return rows
      .map((row) => {
        const file = row.file || {};
        const pick = (size, formats) => {
          const block = file[size] || {};
          for (const f of formats) {
            const u = block?.[f]?.url;
            if (u) return u;
          }
          return "";
        };
        const url = pick("hd", ["gif", "webp"]) || pick("md", ["gif", "webp"]);
        const preview =
          pick("sm", ["webp", "gif"]) ||
          pick("xs", ["webp", "gif"]) ||
          pick("md", ["webp", "gif"]) ||
          url;
        if (!url) return null;
        return {
          slug: row.slug || "",
          title: row.title || "",
          preview,
          url,
        };
      })
      .filter(Boolean);
  }

  async function searchGifs(q) {
    const key = await ensureKlipy();
    const params = new URLSearchParams({
      page: "1",
      per_page: "24",
      customer_id: session().user?.id ? `u${session().user.id}` : "web",
      locale: "us",
      content_filter: "medium",
      format_filter: "gif,webp",
    });
    const path = q ? "gifs/search" : "gifs/trending";
    if (q) params.set("q", q);
    const res = await fetch(
      `https://api.klipy.com/api/v1/${encodeURIComponent(key)}/${path}?${params}`,
      { headers: { Accept: "application/json" } }
    );
    const data = await res.json().catch(() => ({}));
    if (!res.ok) {
      const msg =
        data?.errors?.message?.[0] || data.error || `KLIPY HTTP ${res.status}`;
      throw new Error(msg);
    }
    return parseKlipyClient(data);
  }

  async function openGifPicker(target) {
    gifTarget = target;
    const title = document.getElementById("gif-dialog-title");
    if (title) {
      title.textContent =
        target === "avatar"
          ? "GIF profile avatar"
          : target === "banner"
            ? "GIF profile banner"
            : "Pick a GIF";
    }
    if (gifQuery) gifQuery.value = "";
    if (gifGrid) gifGrid.innerHTML = "<p class=\"build-empty\">Loading…</p>";
    gifDialog?.showModal();
    try {
      const gifs = await searchGifs("");
      renderGifGrid(gifs);
    } catch (err) {
      if (gifGrid) {
        gifGrid.innerHTML = `<p class="build-empty">${escapeHtml(
          err.message || "Could not load GIFs"
        )}</p>`;
      }
    }
  }

  function renderGifGrid(gifs) {
    if (!gifGrid) return;
    if (!gifs.length) {
      gifGrid.innerHTML = '<p class="build-empty">No GIFs found.</p>';
      return;
    }
    gifGrid.innerHTML = gifs
      .map(
        (g) =>
          `<button type="button" data-url="${escapeAttr(g.url)}" title="${escapeAttr(
            g.title || g.slug || "GIF"
          )}"><img src="${escapeAttr(g.preview || g.url)}" alt="" loading="lazy"></button>`
      )
      .join("");
    gifGrid.querySelectorAll("button[data-url]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        const url = btn.getAttribute("data-url") || "";
        gifDialog?.close();
        if (!url) return;
        if (gifTarget === "chat") {
          pendingChatGif = url;
          paintPending(chatPendingGif, url, () => {
            pendingChatGif = "";
            paintPending(chatPendingGif, "");
          });
        } else if (gifTarget === "comment") {
          pendingCommentGif = url;
          paintPending(commentPendingGif, url, () => {
            pendingCommentGif = "";
            paintPending(commentPendingGif, "");
          });
        } else if (gifTarget === "avatar") {
          if (profileStatus) profileStatus.textContent = "Saving GIF avatar…";
          try {
            await patchProfile({ avatar_url: url });
            if (profileStatus) profileStatus.textContent = "GIF avatar saved.";
          } catch (err) {
            if (profileStatus) {
              profileStatus.textContent = err.message || "Avatar save failed";
            }
          }
        } else if (gifTarget === "banner") {
          if (profileStatus) profileStatus.textContent = "Saving GIF banner…";
          try {
            await patchProfile({ banner_url: url });
            if (profileStatus) profileStatus.textContent = "GIF banner saved.";
          } catch (err) {
            if (profileStatus) {
              profileStatus.textContent = err.message || "Banner save failed";
            }
          }
        }
      });
    });
  }

  document.getElementById("gif-search-btn")?.addEventListener("click", async () => {
    if (gifGrid) gifGrid.innerHTML = "<p class=\"build-empty\">Searching…</p>";
    try {
      renderGifGrid(await searchGifs((gifQuery?.value || "").trim()));
    } catch (err) {
      if (gifGrid) {
        gifGrid.innerHTML = `<p class="build-empty">${escapeHtml(
          err.message || "Search failed"
        )}</p>`;
      }
    }
  });

  gifQuery?.addEventListener("keydown", (ev) => {
    if (ev.key === "Enter") {
      ev.preventDefault();
      document.getElementById("gif-search-btn")?.click();
    }
  });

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
      const data = await authRequest("/v1/register", {
        email,
        username,
        password,
      });
      setSession(data.token, data.user);
      if (chatStatus) chatStatus.textContent = "";
    } catch (err) {
      if (chatStatus) chatStatus.textContent = err.message || "Create failed";
    }
  });

  chatForm?.addEventListener("submit", (ev) => {
    ev.preventDefault();
    const body = (chatBody?.value || "").trim();
    if ((!body && !pendingChatGif) || !chatSocket || chatSocket.readyState !== WebSocket.OPEN) {
      return;
    }
    chatSocket.send(JSON.stringify({ body, gif_url: pendingChatGif || undefined }));
    if (chatBody) chatBody.value = "";
    pendingChatGif = "";
    paintPending(chatPendingGif, "");
  });

  document.getElementById("comments-form")?.addEventListener("submit", async (ev) => {
    ev.preventDefault();
    const { token } = session();
    if (!token) {
      if (commentStatus) commentStatus.textContent = "Sign in to comment.";
      return;
    }
    const body = (commentBody?.value || "").trim();
    if (!body && !pendingCommentGif) return;
    if (commentStatus) commentStatus.textContent = "Posting…";
    try {
      const res = await fetch(`${ACCOUNT_API}/v1/comments`, {
        method: "POST",
        headers: {
          Accept: "application/json",
          "Content-Type": "application/json",
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify({
          anilist_id: DEMO_ANILIST_ID,
          body,
          gif_url: pendingCommentGif || undefined,
        }),
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.error || `HTTP ${res.status}`);
      if (commentBody) commentBody.value = "";
      pendingCommentGif = "";
      paintPending(commentPendingGif, "");
      if (commentStatus) commentStatus.textContent = "";
      await loadComments();
    } catch (err) {
      if (commentStatus) commentStatus.textContent = err.message || "Post failed";
    }
  });

  chatGifBtn?.addEventListener("click", () => openGifPicker("chat"));
  document.getElementById("comment-gif-btn")?.addEventListener("click", () => openGifPicker("comment"));
  document.getElementById("profile-avatar-gif")?.addEventListener("click", () => openGifPicker("avatar"));
  document.getElementById("profile-banner-gif")?.addEventListener("click", () => openGifPicker("banner"));
  document.getElementById("profile-clear-avatar")?.addEventListener("click", async () => {
    try {
      await patchProfile({ avatar_url: "" });
      if (profileStatus) profileStatus.textContent = "Avatar cleared.";
    } catch (err) {
      if (profileStatus) profileStatus.textContent = err.message || "Failed";
    }
  });
  document.getElementById("profile-clear-banner")?.addEventListener("click", async () => {
    try {
      await patchProfile({ banner_url: "" });
      if (profileStatus) profileStatus.textContent = "Banner cleared.";
    } catch (err) {
      if (profileStatus) profileStatus.textContent = err.message || "Failed";
    }
  });
  document.getElementById("profile-save")?.addEventListener("click", async () => {
    try {
      await patchProfile({ bio: profileBioInput?.value || "" });
      if (profileStatus) profileStatus.textContent = "Profile saved.";
    } catch (err) {
      if (profileStatus) profileStatus.textContent = err.message || "Save failed";
    }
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
  loadComments();
  paintChatAuth();
  paintProfile();
  connectChat();
})();
