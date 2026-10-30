/* BossKin corporate site — hành vi: menu, mega menu, tab hệ sinh thái, hiện dần khi cuộn. Không phụ thuộc thư viện. */
(function () {
  'use strict';
  var d = document, root = d.documentElement;
  var hdr = d.querySelector('.hdr');
  var reduce = window.matchMedia && matchMedia('(prefers-reduced-motion: reduce)').matches;

  /* Header: nền khi cuộn + đổi sang kiểu sáng khi đang đè lên mục nền sáng */
  var sections = [].slice.call(d.querySelectorAll('main > section, footer'));
  function onScroll() {
    var y = window.scrollY, probe = y + 36;
    hdr.classList.toggle('stuck', y > 8);
    var light = false;
    for (var i = 0; i < sections.length; i++) {
      var s = sections[i], top = s.offsetTop;
      if (probe >= top && probe < top + s.offsetHeight) { light = !s.classList.contains('dark'); break; }
    }
    hdr.classList.toggle('on-light', light && y > 8);
  }
  var ticking = false;
  window.addEventListener('scroll', function () {
    if (!ticking) { ticking = true; requestAnimationFrame(function () { onScroll(); ticking = false; }); }
  }, { passive: true });
  onScroll();

  /* Mega menu (hover + focus + click); Esc đóng */
  var triggers = [].slice.call(d.querySelectorAll('[data-mega]'));
  var closeT;
  function closeAll(except) {
    triggers.forEach(function (b) {
      if (b === except) return;
      b.setAttribute('aria-expanded', 'false');
      var m = d.getElementById(b.getAttribute('data-mega')); if (m) m.classList.remove('open');
    });
  }
  triggers.forEach(function (b) {
    var m = d.getElementById(b.getAttribute('data-mega')), li = b.parentNode;
    function open() { clearTimeout(closeT); closeAll(b); b.setAttribute('aria-expanded', 'true'); m.classList.add('open'); }
    function later() { closeT = setTimeout(function () { closeAll(); }, 140); }
    li.addEventListener('mouseenter', open); li.addEventListener('mouseleave', later);
    m.addEventListener('mouseenter', function () { clearTimeout(closeT); }); m.addEventListener('mouseleave', later);
    b.addEventListener('click', function () { b.getAttribute('aria-expanded') === 'true' ? closeAll() : open(); });
    li.addEventListener('focusout', function (e) { if (!li.contains(e.relatedTarget)) later(); });
  });
  d.addEventListener('keydown', function (e) { if (e.key === 'Escape') { closeAll(); setPanel(false); } });
  d.addEventListener('click', function (e) { if (!e.target.closest('.nav')) closeAll(); });

  /* Menu điện thoại */
  var burger = d.querySelector('.burger'), panel = d.getElementById('mpanel');
  function setPanel(on) {
    if (!burger) return;
    burger.setAttribute('aria-expanded', on ? 'true' : 'false');
    burger.setAttribute('aria-label', on ? burger.dataset.close : burger.dataset.open);
    panel.classList.toggle('open', on);
    root.style.overflow = on ? 'hidden' : '';
    if (on) { hdr.classList.add('stuck'); hdr.classList.remove('on-light'); } else onScroll();
  }
  if (burger) {
    burger.addEventListener('click', function () { setPanel(burger.getAttribute('aria-expanded') !== 'true'); });
    panel.addEventListener('click', function (e) { if (e.target.closest('a')) setPanel(false); });
    window.addEventListener('resize', function () { if (window.innerWidth > 860) setPanel(false); });
  }

  /* Hệ sinh thái: tab (chuột, bàn phím, hash) */
  var tabs = [].slice.call(d.querySelectorAll('.eco-item')), panels = [].slice.call(d.querySelectorAll('.eco-panel'));
  function select(id, focus) {
    tabs.forEach(function (t) {
      var on = t.dataset.id === id;
      t.setAttribute('aria-selected', on ? 'true' : 'false'); t.tabIndex = on ? 0 : -1;
      if (on && focus) t.focus();
    });
    panels.forEach(function (p) { if (p.dataset.id === id) p.setAttribute('data-on', ''); else p.removeAttribute('data-on'); });
    var cur = d.querySelector('.eco-item[aria-selected=true]');
    if (cur && window.innerWidth <= 1100 && cur.parentNode.scrollTo) cur.parentNode.scrollTo({ left: cur.offsetLeft - 20, behavior: reduce ? 'auto' : 'smooth' });
  }
  tabs.forEach(function (t, i) {
    t.addEventListener('click', function () { select(t.dataset.id); });
    t.addEventListener('mouseenter', function () { if (window.matchMedia('(hover:hover) and (min-width:1101px)').matches) select(t.dataset.id); });
    t.addEventListener('keydown', function (e) {
      var k = e.key, n = null;
      if (k === 'ArrowDown' || k === 'ArrowRight') n = tabs[(i + 1) % tabs.length];
      if (k === 'ArrowUp' || k === 'ArrowLeft') n = tabs[(i - 1 + tabs.length) % tabs.length];
      if (n) { e.preventDefault(); select(n.dataset.id, true); }
    });
  });
  d.querySelectorAll('[data-go-eco]').forEach(function (a) {
    a.addEventListener('click', function () { select(a.dataset.goEco); });
  });
  var h = (location.hash || '').match(/^#eco-(\w+)/); if (h) select(h[1]);

  /* Hiện dần khi cuộn (IntersectionObserver); thiếu hỗ trợ → hiện hết */
  var rv = [].slice.call(d.querySelectorAll('.rv'));
  function showAll() { rv.forEach(function (e) { e.classList.add('in'); }); }
  if (!('IntersectionObserver' in window) || reduce) { showAll(); }
  else {
    var io = new IntersectionObserver(function (es) {
      es.forEach(function (e) { if (e.isIntersecting) { e.target.classList.add('in'); io.unobserve(e.target); } });
    }, { rootMargin: '0px 0px 60% 0px', threshold: 0 });
    rv.forEach(function (e) { io.observe(e); });
    /* chụp cả trang / in / người không cuộn: sau vài giây hiện hết để không còn khối trống */
    window.addEventListener('load', function () { setTimeout(showAll, 2500); });
    window.addEventListener('beforeprint', showAll);
  }

  /* Liên hệ từ site-config.js (dùng chung toàn site) */
  var cfg = window.BOSSKIN || {};
  d.querySelectorAll('[data-contact]').forEach(function (a) {
    if (cfg.contactEmail) a.href = 'mailto:' + cfg.contactEmail;
  });
  d.querySelectorAll('[data-phone]').forEach(function (a) {
    if (cfg.contactPhone) { a.textContent = cfg.contactPhone; a.href = 'tel:' + cfg.contactPhone.replace(/\s+/g, ''); } else a.hidden = true;
  });
  var yr = d.getElementById('yr'); if (yr) yr.textContent = new Date().getFullYear();
})();
