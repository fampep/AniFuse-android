(() => {
  const A = window.AniFuseAccount;
  if (!A) return;
  A.wireTopbar();
  A.markDock("chat");

  const chatLog = document.getElementById("chat-log");
  const chatBody = document.getElementById("chat-body");
  const chatWho = document.getElementById("chat-who");
  const chatPendingGif = document.getElementById("chat-pending-gif");
  let chatSocket = null;
  let pendingChatGif = "";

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
      const res = await fetch(`${A.ACCOUNT_API}/v1/stats`, {
        headers: { Accept: "application/json" },
      });
      if (!res.ok) return;
      const data = await res.json();
      const users = document.getElementById("stat-users");
      const active = document.getElementById("stat-active");
      const downloads = document.getElementById("stat-downloads");
      if (users) users.textContent = fmtCount(data.total_users);
      if (active) active.textContent = fmtCount(data.active_users_24h);
      if (downloads) downloads.textContent = fmtCount(data.total_downloads);
    } catch (_) {}
  }

  function appendChat(msg) {
    if (!chatLog || !msg) return;
    const el = document.createElement("article");
    el.className = "chat-msg";
    const stamp = msg.created_at ? A.when(msg.created_at) : "";
    const gif = msg.gif_url
      ? `<img class="chat-msg-gif" src="${A.escapeAttr(msg.gif_url)}" alt="GIF" loading="lazy">`
      : "";
    const body = msg.body ? `<p>${A.escapeHtml(msg.body)}</p>` : "";
    el.innerHTML =
      A.avatarMarkup(msg.avatar_url, msg.username) +
      `<div class="chat-msg-main">` +
      `<strong>@${A.escapeHtml(msg.username || "user")}</strong>` +
      (stamp ? ` <span>${A.escapeHtml(stamp)}</span>` : "") +
      body +
      gif +
      `</div>`;
    chatLog.appendChild(el);
    chatLog.scrollTop = chatLog.scrollHeight;
  }

  async function loadHistory() {
    if (!chatLog) return;
    chatLog.innerHTML = "";
    try {
      const res = await fetch(`${A.ACCOUNT_API}/v1/chat/history`, {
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

  function paintAuth() {
    const signed = A.paintSignedGate();
    const { user } = A.session();
    const chatSend = document.getElementById("chat-send");
    const chatAuth = document.getElementById("chat-auth");
    if (chatAuth) chatAuth.classList.toggle("is-hidden", signed);
    if (chatSend) chatSend.classList.toggle("is-hidden", !signed);
    if (chatWho) {
      chatWho.textContent = signed ? `Signed in as @${user.username}` : "";
    }
    if (signed) connectChat();
  }

  function connectChat() {
    const { token } = A.session();
    if (!token || typeof WebSocket === "undefined") return;
    if (chatSocket) {
      try {
        chatSocket.close();
      } catch (_) {}
      chatSocket = null;
    }
    const wsUrl =
      A.ACCOUNT_API.replace(/^http/, "ws") +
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

  const gif = A.wireGifDialog({
    onPick: (url) => {
      pendingChatGif = url;
      A.paintPending(chatPendingGif, url, () => {
        pendingChatGif = "";
        A.paintPending(chatPendingGif, "");
      });
    },
  });

  A.wireAuthForm({ onSignedIn: paintAuth });
  window.addEventListener("anifuse:session", paintAuth);

  document.getElementById("chat-gif-btn")?.addEventListener("click", () =>
    gif.open("chat", "Pick a GIF")
  );

  document.getElementById("chat-form")?.addEventListener("submit", (ev) => {
    ev.preventDefault();
    const body = (chatBody?.value || "").trim();
    if (
      (!body && !pendingChatGif) ||
      !chatSocket ||
      chatSocket.readyState !== WebSocket.OPEN
    ) {
      return;
    }
    chatSocket.send(
      JSON.stringify({ body, gif_url: pendingChatGif || undefined })
    );
    if (chatBody) chatBody.value = "";
    pendingChatGif = "";
    A.paintPending(chatPendingGif, "");
  });

  loadStats();
  loadHistory();
  paintAuth();
  A.me().then(paintAuth).catch(() => {});
})();
