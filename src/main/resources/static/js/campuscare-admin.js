/* Isolated navigation behaviour for CampusCare administrative pages only. */
(() => {
  'use strict';
  const body = document.body;
  if (!body || !body.classList.contains('cc-admin-page')) return;

  const toggle = document.querySelector('[data-admin-menu-toggle]');
  const nav = document.querySelector('.cc-workspace-header--admin .cc-workspace-nav');
  const setOpen = (open) => {
    if (!toggle || !nav) return;
    nav.classList.toggle('is-open', Boolean(open));
    toggle.setAttribute('aria-expanded', String(Boolean(open)));
    toggle.setAttribute('aria-label', open ? 'Close navigation' : 'Open navigation');
    toggle.innerHTML = '<i data-lucide="' + (open ? 'x' : 'menu') + '" aria-hidden="true"></i>';
    if (window.lucide && typeof window.lucide.createIcons === 'function') {
      window.lucide.createIcons({ attrs: { 'stroke-width': 1.8 } });
    }
  };
  setOpen(false);

  toggle?.addEventListener('click', () => setOpen(!nav?.classList.contains('is-open')));
  nav?.querySelectorAll('a').forEach(link => link.addEventListener('click', () => setOpen(false)));
  document.addEventListener('keydown', event => {
    if (event.key === 'Escape') setOpen(false);
  });
  window.addEventListener('resize', () => {
    if (!window.matchMedia('(max-width: 760px)').matches) setOpen(false);
  }, { passive: true });

  // Lightweight, client-side column sorting. This only reorders rows already
  // rendered by Thymeleaf; it never changes server-side filtering or access.
  document.querySelectorAll('.cc-admin-page table').forEach((table) => {
    const header = table.tHead?.rows?.[0];
    const bodyRows = table.tBodies?.[0];
    if (!header || !bodyRows) return;

    Array.from(header.cells).forEach((cell, columnIndex) => {
      if (cell.dataset.sortManaged === 'true') return;
      const label = cell.textContent.trim();
      if (!label || /^(action|actions)$/i.test(label)) return;
      cell.classList.add('cc-admin-sortable-heading');
      cell.tabIndex = 0;
      cell.setAttribute('role', 'button');
      cell.setAttribute('aria-label', `Sort by ${label}`);
      let ascending = true;

      const sort = () => {
        const rows = Array.from(bodyRows.rows).filter((row) => !row.querySelector('td[colspan]'));
        const emptyRows = Array.from(bodyRows.rows).filter((row) => row.querySelector('td[colspan]'));
        const collator = new Intl.Collator(undefined, { numeric: true, sensitivity: 'base' });
        rows.sort((a, b) => {
          const left = a.cells[columnIndex]?.innerText?.trim() || '';
          const right = b.cells[columnIndex]?.innerText?.trim() || '';
          return collator.compare(left, right) * (ascending ? 1 : -1);
        });
        rows.forEach((row) => bodyRows.appendChild(row));
        emptyRows.forEach((row) => bodyRows.appendChild(row));
        Array.from(header.cells).forEach((other) => other.removeAttribute('aria-sort'));
        cell.setAttribute('aria-sort', ascending ? 'ascending' : 'descending');
        ascending = !ascending;
      };
      cell.addEventListener('click', sort);
      cell.addEventListener('keydown', (event) => {
        if (event.key === 'Enter' || event.key === ' ') {
          event.preventDefault();
          sort();
        }
      });
    });
  });
})();
