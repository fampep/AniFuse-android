(() => {
  const A = window.AniFuseAccount;
  if (!A) return;
  A.wireTopbar();
  A.markDock("profile");

  const profileBanner = document.getElementById("profile-banner");
  const profileAvatar = document.getElementById("profile-avatar");
  const profileBio = document.getElementById("profile-bio");
  const profileBioInput = document.getElementById("profile-bio-input");
  const profileStatus = document.getElementById("profile-status");

  function paintProfile() {
    const signed = A.paintSignedGate();
    const { user } = A.session();
    if (!signed || !user) return;
    if (profileBio) profileBio.textContent = user.bio || "No bio yet.";
    if (profileBioInput) profileBioInput.value = user.bio || "";
    if (profileAvatar) {
      profileAvatar.src = user.avatar_url || "";
      profileAvatar.style.visibility = user.avatar_url ? "visible" : "hidden";
    }
    if (profileBanner) {
      profileBanner.style.backgroundImage = user.banner_url
        ? `url("${String(user.banner_url).replace(/"/g, "")}")`
        : "";
    }
  }

  const gif = A.wireGifDialog({
    onPick: async (url, target) => {
      if (profileStatus) profileStatus.textContent = "Saving…";
      try {
        if (target === "avatar") await A.patchProfile({ avatar_url: url });
        if (target === "banner") await A.patchProfile({ banner_url: url });
        if (profileStatus) profileStatus.textContent = "Saved.";
        paintProfile();
      } catch (err) {
        if (profileStatus) profileStatus.textContent = err.message || "Save failed";
      }
    },
  });

  A.wireAuthForm({ onSignedIn: paintProfile });
  window.addEventListener("anifuse:session", paintProfile);

  document.getElementById("profile-avatar-gif")?.addEventListener("click", () =>
    gif.open("avatar", "GIF profile avatar")
  );
  document.getElementById("profile-banner-gif")?.addEventListener("click", () =>
    gif.open("banner", "GIF profile banner")
  );
  document.getElementById("profile-clear-avatar")?.addEventListener("click", async () => {
    try {
      await A.patchProfile({ avatar_url: "" });
      if (profileStatus) profileStatus.textContent = "Avatar cleared.";
      paintProfile();
    } catch (err) {
      if (profileStatus) profileStatus.textContent = err.message || "Failed";
    }
  });
  document.getElementById("profile-clear-banner")?.addEventListener("click", async () => {
    try {
      await A.patchProfile({ banner_url: "" });
      if (profileStatus) profileStatus.textContent = "Banner cleared.";
      paintProfile();
    } catch (err) {
      if (profileStatus) profileStatus.textContent = err.message || "Failed";
    }
  });
  document.getElementById("profile-save")?.addEventListener("click", async () => {
    try {
      await A.patchProfile({ bio: profileBioInput?.value || "" });
      if (profileStatus) profileStatus.textContent = "Profile saved.";
      paintProfile();
    } catch (err) {
      if (profileStatus) profileStatus.textContent = err.message || "Save failed";
    }
  });

  paintProfile();
  A.me().then(paintProfile).catch(() => {});
})();
