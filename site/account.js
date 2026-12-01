(() => {
  const ACCOUNT_API = "https://account.anikitty.moe";
  const TOKEN_KEY = "anifuse_account_token";
  const USER_KEY = "anifuse_account_user";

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
    window.dispatchEvent(new CustomEvent("anifuse:session", { detail: session() }));
  }

  function clearSession() {
    setSession("", null);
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

  async function me() {
    const { token } = session();
    if (!token) return null;
    const res = await fetch(`${ACCOUNT_API}/v1/me`, {
      headers: {
        Accept: "application/json",
        Authorization: `Bearer ${token}`,
      },
    });
    if (res.status === 401) {
      clearSession();
      return null;
    }
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.error || `HTTP ${res.status}`);
    setSession(token, data.user);
    return data.user;
  }

  function avatarMarkup(url, username) {
    const letter = String(username || "?").slice(0, 1).toUpperCase();
    if (url) {
      return `<img class="chat-msg-avatar" src="${escapeAttr(url)}" alt="" loading="lazy">`;
    }
    return `<div class="chat-msg-avatar is-empty" aria-hidden="true">${escapeHtml(letter)}</div>`;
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

  function wireGifDialog({ onPick } = {}) {
    const gifDialog = document.getElementById("gif-dialog");
    const gifGrid = document.getElementById("gif-grid");
    const gifQuery = document.getElementById("gif-query");
    const title = document.getElementById("gif-dialog-title");
    let currentTarget = "chat";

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
        btn.addEventListener("click", () => {
          const url = btn.getAttribute("data-url") || "";
          gifDialog?.close();
          if (url) onPick?.(url, currentTarget);
        });
      });
    }

    async function open(target, label) {
      currentTarget = target;
      if (title) title.textContent = label || "Pick a GIF";
      if (gifQuery) gifQuery.value = "";
      if (gifGrid) gifGrid.innerHTML = '<p class="build-empty">Loading…</p>';
      gifDialog?.showModal();
      try {
        renderGifGrid(await searchGifs(""));
      } catch (err) {
        if (gifGrid) {
          gifGrid.innerHTML = `<p class="build-empty">${escapeHtml(
            err.message || "Could not load GIFs"
          )}</p>`;
        }
      }
    }

    document.getElementById("gif-search-btn")?.addEventListener("click", async () => {
      if (gifGrid) gifGrid.innerHTML = '<p class="build-empty">Searching…</p>';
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

    return { open };
  }

  function wireAuthForm({ onSignedIn } = {}) {
    const chatStatus = document.getElementById("chat-status");
    document.getElementById("chat-login")?.addEventListener("click", async () => {
      const email = document.getElementById("chat-email")?.value || "";
      const password = document.getElementById("chat-password")?.value || "";
      if (chatStatus) chatStatus.textContent = "Signing in…";
      try {
        const data = await authRequest("/v1/login", { email, password });
        setSession(data.token, data.user);
        if (chatStatus) chatStatus.textContent = "";
        onSignedIn?.(data.user);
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
        onSignedIn?.(data.user);
      } catch (err) {
        if (chatStatus) chatStatus.textContent = err.message || "Create failed";
      }
    });
    document.getElementById("account-logout")?.addEventListener("click", async () => {
      const { token } = session();
      if (token) {
        await fetch(`${ACCOUNT_API}/v1/logout`, {
          method: "POST",
          headers: { Authorization: `Bearer ${token}` },
        }).catch(() => {});
      }
      clearSession();
      onSignedIn?.(null);
    });
  }

  function paintSignedGate() {
    const { token, user } = session();
    const signed = !!token && user && user.username;
    document.querySelectorAll("[data-signed-show]").forEach((el) => {
      el.classList.toggle("is-hidden", !signed);
    });
    document.querySelectorAll("[data-signed-hide]").forEach((el) => {
      el.classList.toggle("is-hidden", signed);
    });
    document.querySelectorAll("[data-user-name]").forEach((el) => {
      el.textContent = signed ? `@${user.username}` : "";
    });
    return signed;
  }

  function markDock(active) {
    document.querySelectorAll(".app-dock a[data-dock]").forEach((a) => {
      a.classList.toggle("is-on", a.dataset.dock === active);
    });
  }

  function wireTopbar() {
    const topbar = document.getElementById("topbar");
    if (!topbar) return;
    const onScroll = () => {
      topbar.classList.toggle("is-scrolled", window.scrollY > 16);
    };
    onScroll();
    window.addEventListener("scroll", onScroll, { passive: true });
  }

  window.AniFuseAccount = {
    ACCOUNT_API,
    session,
    setSession,
    clearSession,
    authRequest,
    patchProfile,
    me,
    when,
    escapeHtml,
    escapeAttr,
    avatarMarkup,
    paintPending,
    searchGifs,
    wireGifDialog,
    wireAuthForm,
    paintSignedGate,
    markDock,
    wireTopbar,
  };
})();
