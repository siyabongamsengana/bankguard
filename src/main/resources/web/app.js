'use strict';
// BankGuard motion is intentionally subtle and only affects presentation.
(() => {
  const dialogs = Array.from(document.querySelectorAll('.modal-backdrop'));
  let previousFocus = null;
  const close = () => {
    dialogs.forEach(dialog => { dialog.classList.remove('open'); dialog.setAttribute('aria-hidden','true'); });
    document.body.style.overflow = '';
    previousFocus?.focus?.();
  };
  document.querySelectorAll('[data-open]').forEach(button => button.addEventListener('click', () => {
    const dialog = document.getElementById(button.dataset.open);
    if (!dialog) return;
    previousFocus = document.activeElement;
    dialog.classList.add('open'); dialog.setAttribute('aria-hidden','false');
    document.body.style.overflow='hidden';
    dialog.querySelector('input:not([type=hidden]),textarea,select')?.focus();
  }));
  document.querySelectorAll('[data-close]').forEach(button=>button.addEventListener('click',close));
  dialogs.forEach(dialog=>dialog.addEventListener('click',ev=>{if(ev.target===dialog)close();}));
  document.addEventListener('keydown', (event) => {
    if (event.key === 'Escape') { close(); closeSide(); }
    const dialog = dialogs.find(item => item.classList.contains('open'));
    if (event.key !== 'Tab' || !dialog) return;
    const focusable = [...dialog.querySelectorAll('button, input:not([type=hidden]), textarea, select, a[href]')];
    const first = focusable[0], last = focusable.at(-1);
    if (event.shiftKey && document.activeElement === first) {
      event.preventDefault();
      last?.focus();
    } else if (!event.shiftKey && document.activeElement === last) {
      event.preventDefault();
      first?.focus();
    }
  });
  const side = document.getElementById('sidebar');
  const shade = document.querySelector('[data-close-sidebar]');
  const navToggle = document.querySelector('[data-sidebar]');
  const setNavigation = (open) => {
    side?.classList.toggle('mobile-open', open);
    shade?.classList.toggle('visible', open);
    navToggle?.setAttribute('aria-expanded', String(open));
  };
  const closeSide = () => setNavigation(false);
  navToggle?.addEventListener('click', () => setNavigation(!side?.classList.contains('mobile-open')));
  shade?.addEventListener('click',closeSide);
  document.querySelectorAll('.table-search').forEach(input => {
    const table = input.closest('.data-surface')?.querySelector('tbody');
    if (!table) return;
    input.addEventListener('input', () => {
      const q = input.value.toLocaleLowerCase().trim();
      table.querySelectorAll('tr:not(.empty-row)').forEach(row => {
        row.hidden = !row.textContent.toLocaleLowerCase().includes(q);
      });
    });
  });
  if (!window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
    document.querySelectorAll('[data-count]').forEach(el => {
      const target = Number(el.dataset.count);
      if (!Number.isFinite(target) || target > 10000 || target <= 1) return;
      const duration = 650, start = performance.now();
      const tick = time => {
        const fraction = Math.min(1,(time-start)/duration);
        const eased = 1-Math.pow(1-fraction,3);
        el.textContent = String(Math.round(target*eased));
        if (fraction < 1 && el.isConnected) requestAnimationFrame(tick);
      };
      requestAnimationFrame(tick);
    });
  }
})();

document.querySelectorAll('input[type="password"]').forEach((field) => {
  const toggle = document.createElement('button');
  toggle.type = 'button';
  toggle.className = 'secondary password-toggle';
  toggle.textContent = 'Show password';
  toggle.setAttribute('aria-pressed', 'false');
  field.parentElement.after(toggle);
  toggle.addEventListener('click', () => {
    const visible = field.type === 'password';
    field.type = visible ? 'text' : 'password';
    toggle.textContent = visible ? 'Hide password' : 'Show password';
    toggle.setAttribute('aria-pressed', String(visible));
  });
});
