(() => {
  const A = window.AniFuseAccount;
  if (!A) return;
  A.wireTopbar();
  A.markDock("comments");

  const DEMO_ANILIST_ID = 1;
  const commentsLog = document.getElementById("comments-log");
  const commentBody = document.getElementById("comment-body");
  const commentStatus = document.getElementById("comment-status");
  const commentPendingGif = document.getElementById("comment-pending-gif");
  let pendingCommentGif = "";

  function appendComment(c) {
    if (!commentsLog || !c) return;
    const el = document.createElement("article");
    el.className = "chat-msg";
    const stamp = c.created_at ? A.when(c.created_at) : "";
    const gif = c.gif_url
      ? `<img class="chat-msg-gif" src="${A.escapeAttr(c.gif_url)}" alt="GIF" loading="lazy">`
      : "";
    const body = c.body ? `<p>${A.escapeHtml(c.body)}</p>` : "";
    el.innerHTML =
      A.avatarMarkup(c.avatar_url, c.username) +
      `<div class="chat-msg-main">` +
      `<strong>@${A.escapeHtml(c.username || "user")}</strong>` +
      (stamp ? ` <span>${A.escapeHtml(stamp)}</span>` : "") +
      body +
      gif +
      `</div>`;
    commentsLog.appendChild(el);
  }

  async function loadComments() {
    if (!commentsLog) return;
    commentsLog.innerHTML = "";
    try {
      const res = await fetch(
        `${A.ACCOUNT_API}/v1/comments?anilist_id=${DEMO_ANILIST_ID}`,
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

  const gif = A.wireGifDialog({
    onPick: (url) => {
      pendingCommentGif = url;
      A.paintPending(commentPendingGif, url, () => {
        pendingCommentGif = "";
        A.paintPending(commentPendingGif, "");
      });
    },
  });

  const paint = () => A.paintSignedGate();
  A.wireAuthForm({ onSignedIn: paint });
  window.addEventListener("anifuse:session", paint);

  document.getElementById("comment-gif-btn")?.addEventListener("click", () =>
    gif.open("comment", "Pick a GIF")
  );

  document.getElementById("comments-form")?.addEventListener("submit", async (ev) => {
    ev.preventDefault();
    const { token } = A.session();
    if (!token) {
      if (commentStatus) commentStatus.textContent = "Sign in to comment.";
      return;
    }
    const body = (commentBody?.value || "").trim();
    if (!body && !pendingCommentGif) return;
    if (commentStatus) commentStatus.textContent = "Posting…";
    try {
      const res = await fetch(`${A.ACCOUNT_API}/v1/comments`, {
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
      A.paintPending(commentPendingGif, "");
      if (commentStatus) commentStatus.textContent = "";
      await loadComments();
    } catch (err) {
      if (commentStatus) commentStatus.textContent = err.message || "Post failed";
    }
  });

  paint();
  loadComments();
  A.me().then(paint).catch(() => {});
})();
