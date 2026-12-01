(() => {
  const A = window.AniFuseAccount;
  if (!A) return;
  A.wireTopbar();
  A.markDock("settings");
  const paint = () => A.paintSignedGate();
  A.wireAuthForm({ onSignedIn: paint });
  window.addEventListener("anifuse:session", paint);
  paint();
  A.me().then(paint).catch(() => {});
})();
