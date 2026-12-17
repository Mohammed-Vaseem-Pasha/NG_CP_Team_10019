// Visual effects only: no app logic, API calls or form handling.
(() => {
  if (matchMedia("(prefers-reduced-motion: reduce)").matches) return;
  const bar = document.body.appendChild(document.createElement("div"));
  bar.className = "cb-progress";
  addEventListener("scroll", () => {
    const max = document.documentElement.scrollHeight - innerHeight;
    bar.style.transform = `scaleX(${max > 0 ? scrollY / max : 0})`;
  }, { passive: true });
  const seen = new IntersectionObserver((entries) => entries.forEach((e) => {
    if (!e.isIntersecting) return;
    e.target.animate([{ opacity: 0, transform: "translateY(40px)" }, { opacity: 1, transform: "none" }],
      { duration: 700, easing: "cubic-bezier(.22,1,.36,1)" });
    seen.unobserve(e.target);
  }), { threshold: 0.1 });
  document.querySelectorAll("main .card, .section .card, .section-header").forEach((el) => seen.observe(el));
  document.addEventListener("pointerdown", (e) => {
    const btn = e.target.closest(".btn");
    if (!btn) return;
    const box = btn.getBoundingClientRect(), size = Math.max(box.width, box.height);
    const dot = document.createElement("span");
    dot.className = "cb-ripple";
    dot.style.cssText = `width:${size}px;height:${size}px;left:${e.clientX - box.left - size / 2}px;top:${e.clientY - box.top - size / 2}px`;
    btn.appendChild(dot);
    setTimeout(() => dot.remove(), 650);
  });
})();
