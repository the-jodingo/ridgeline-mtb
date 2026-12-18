const toggle = document.querySelector('.menu-toggle');
const nav = document.querySelector('.nav');
const closeNav = () => {
  nav.classList.remove('open');
  toggle?.setAttribute('aria-expanded', 'false');
};
toggle?.addEventListener('click', () => {
  const open = nav.classList.toggle('open');
  toggle.setAttribute('aria-expanded', String(open));
});
nav?.querySelectorAll('a').forEach(link => link.addEventListener('click', closeNav));
document.addEventListener('keydown', e => {
  if (e.key === 'Escape' && nav?.classList.contains('open')) {
    closeNav();
    toggle?.focus();
  }
});

// Ticker: moving text needs a way to stop it (WCAG 2.2.2)
const ticker = document.querySelector('.ticker');
ticker?.querySelector('.ticker-pause').addEventListener('click', e => {
  const paused = ticker.classList.toggle('paused');
  e.currentTarget.textContent = paused ? 'PLAY' : 'PAUSE';
});

// Reveal each block once as it scrolls into view
const reveal = new IntersectionObserver(entries => entries.forEach(entry => {
  if (entry.isIntersecting) {
    entry.target.classList.add('in');
    reveal.unobserve(entry.target);
  }
}), { rootMargin: '0px 0px -10% 0px' });
document.querySelectorAll('[data-reveal]').forEach(el => reveal.observe(el));
