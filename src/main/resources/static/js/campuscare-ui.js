/* CampusCare premium frontend enhancements.
 * Presentation-only: no fetch routes, form actions, field names, or role checks are changed here.
 * Optional libraries are loaded from pinned CDN versions and fail open if unavailable.
 */
(function () {
  'use strict';

  const path = window.location.pathname.replace(/\/$/, '') || '/';
  const reducedMotion = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  const scriptPromises = new Map();

  function loadScript(id, src) {
    if (scriptPromises.has(id)) return scriptPromises.get(id);
    if (document.getElementById(id)) return Promise.resolve();
    const promise = new Promise((resolve, reject) => {
      const script = document.createElement('script');
      script.id = id;
      script.src = src;
      script.async = true;
      script.onload = () => resolve();
      script.onerror = () => { script.remove(); reject(new Error('Unable to load ' + id)); };
      document.head.appendChild(script);
    });
    scriptPromises.set(id, promise);
    return promise;
  }

  function loadLucide() {
    if (window.lucide && typeof window.lucide.createIcons === 'function') return Promise.resolve();
    return loadScript('cc-lucide', 'https://unpkg.com/lucide@1.89.0/dist/umd/lucide.min.js');
  }

  function refreshIcons() {
    if (window.lucide && typeof window.lucide.createIcons === 'function') {
      window.lucide.createIcons({ attrs: { 'stroke-width': 1.8 } });
    }
  }

  const workspace = (() => {
    if (path === '/student/dashboard' || path === '/student/file-grievance' || path === '/my-grievances' || path === '/grievance') {
      return { role: 'Student workspace', items: [
        ['Dashboard', '/student/dashboard', 'layout-dashboard'],
        ['Submit grievance', '/student/file-grievance', 'file-plus-2'],
        ['My grievances', '/my-grievances', 'files']
      ]};
    }
    if (path === '/admin/college/dashboard') return { role: 'College administration', userRole: 'Department Admin', items: [['Department overview', path, 'layout-dashboard']] };
    if (path === '/admin/hostel/dashboard') return { role: 'Hostel administration', userRole: 'Hostel Admin', items: [['Hostel overview', path, 'layout-dashboard']] };
    if (path === '/dept-admin/dashboard') return { role: 'Department administration', userRole: 'Department Admin', items: [['Department overview', path, 'layout-dashboard'], ['Assigned queue', '#cc-queue', 'list-checks'], ['Shared admin cases', '#cc-queue', 'users']] };
    if (path === '/reviewer/dashboard') return { role: 'Independent review', userRole: 'Independent Reviewer', items: [['Overview', path, 'layout-dashboard'], ['Confidential queue', '#cc-queue', 'shield-check']] };
    if (path === '/super-admin/dashboard') return { role: 'Super admin', userRole: 'Super Admin', items: [['Institution overview', path, 'layout-dashboard'], ['Analytics', '#cc-analytics', 'chart-no-axes-combined'], ['Institution queue', '#cc-all-grievances', 'inbox']] };
    return null;
  })();

  function assignSectionAnchors() {
    const headings = Array.from(document.querySelectorAll('h1,h2,h3,h4'));
    const findHeading = matcher => headings.find(node => matcher.test((node.textContent || '').trim()));
    const attachId = (node, id) => {
      if (!node) return;
      const container = node.closest('.bg-white, .card, .premium-card, .table-container, section') || node.parentElement || node;
      if (!container.id) container.id = id;
    };
    attachId(findHeading(/ticket queue|hostel ticket queue|confidential grievance queue|complaint queue|grievance queue/i), 'cc-queue');
    attachId(findHeading(/recent tickets|recent grievances|my grievances/i), 'cc-queue');
    attachId(findHeading(/all institution grievances/i), 'cc-all-grievances');
    const form = document.querySelector('#grievanceForm, form[th\\:action="/student/file-grievance"]');
    if (form && !form.id) form.id = 'cc-queue';
    if (path === '/my-grievances' && !document.getElementById('cc-queue')) {
      const table = document.querySelector('.table-container, table');
      if (table && !table.id) table.id = 'cc-queue';
    }
    if (path === '/dept-admin/dashboard' && !document.getElementById('cc-queue')) {
      const table = document.querySelector('.table-responsive, table');
      if (table && !table.id) table.id = 'cc-queue';
    }
    if (path === '/super-admin/dashboard') {
      const firstChartRow = document.querySelector('.container-fluid > .cc-super-admin-charts');
      if (firstChartRow && !firstChartRow.id) firstChartRow.id = 'cc-analytics';
    }
  }

  function makeWorkspaceTopbar() {
    // Administrative pages render their own role-aware Thymeleaf header.
    if (!workspace || document.body.classList.contains('cc-admin-page')) return;
    assignSectionAnchors();

    const legacyNav = document.querySelector('.cc-student-nav, .cc-reviewer-page > nav, body > .navbar');
    const legacyLogout = Array.from(document.querySelectorAll('form')).find(form => /\/logout\/?$/.test(form.getAttribute('action') || ''));
    const csrfInput = document.querySelector('input[name="_csrf"]');

    let userName = '';
    const nameCandidates = [
      '.cc-student-nav .pr-3 .text-sm',
      '.cc-reviewer-page > nav .md\\:flex span',
      'body > .navbar .nav-right .user-name',
      'body > .navbar .nav-right span'
    ];
    for (const selector of nameCandidates) {
      const candidate = document.querySelector(selector);
      const value = candidate ? (candidate.textContent || '').trim() : '';
      if (value && !/USN|reviewer|student workspace/i.test(value)) { userName = value; break; }
    }
    if (!userName) userName = workspace.userRole || (workspace.role === 'Independent review' ? 'Reviewer' : 'Student');

    const header = document.createElement('header');
    header.className = 'cc-workspace-header';
    header.setAttribute('data-cc-workspace-header', '');
    const inner = document.createElement('div');
    inner.className = 'cc-workspace-header__inner';

    const brand = document.createElement('a');
    brand.className = 'cc-workspace-brand';
    brand.href = '/';
    brand.setAttribute('aria-label', 'CampusCare home');
    brand.innerHTML = '<span class="cc-workspace-brand__mark" aria-hidden="true"><i data-lucide="landmark"></i></span><span class="cc-workspace-brand__copy"><strong>CampusCare</strong><small>GSSS INSTITUTE · MYSURU</small></span>';

    const toggle = document.createElement('button');
    toggle.className = 'cc-workspace-menu-toggle';
    toggle.type = 'button';
    toggle.setAttribute('aria-controls', 'cc-workspace-top-navigation');
    toggle.setAttribute('aria-expanded', 'false');
    toggle.setAttribute('aria-label', 'Open navigation');
    toggle.innerHTML = '<i data-lucide="menu" aria-hidden="true"></i>';

    const nav = document.createElement('nav');
    nav.className = 'cc-workspace-nav';
    nav.id = 'cc-workspace-top-navigation';
    nav.setAttribute('aria-label', 'Workspace navigation');
    const navItems = document.createElement('div');
    navItems.className = 'cc-workspace-nav__items';
    workspace.items.forEach(([title, href, iconName]) => {
      const link = document.createElement('a');
      link.className = 'cc-workspace-nav__link';
      link.href = href;
      const isActive = href === path || (href === '/student/file-grievance' && path === '/grievance');
      if (isActive) {
        link.classList.add('is-active');
        link.setAttribute('aria-current', 'page');
      }
      const icon = document.createElement('i');
      icon.setAttribute('data-lucide', iconName);
      icon.setAttribute('aria-hidden', 'true');
      const label = document.createElement('span');
      label.textContent = title;
      link.append(icon, label);
      if (href.startsWith('#')) link.addEventListener('click', () => setWorkspaceMenuOpen(false));
      navItems.appendChild(link);
    });
    nav.appendChild(navItems);

    const actions = document.createElement('div');
    actions.className = 'cc-workspace-actions';
    const user = document.createElement('div');
    user.className = 'cc-workspace-user';
    user.setAttribute('aria-label', 'Signed-in user');
    const avatar = document.createElement('span');
    avatar.className = 'cc-workspace-avatar';
    avatar.setAttribute('aria-hidden', 'true');
    avatar.textContent = (userName.trim().charAt(0) || 'U').toUpperCase();
    const userCopy = document.createElement('span');
    userCopy.className = 'cc-workspace-user__copy';
    const strong = document.createElement('strong');
    strong.textContent = userName;
    const small = document.createElement('small');
    small.textContent = workspace.userRole || workspace.role;
    userCopy.append(strong, small);
    user.append(avatar, userCopy);

    const home = document.createElement('a');
    home.className = 'cc-workspace-home';
    home.href = '/';
    home.innerHTML = '<i data-lucide="house" aria-hidden="true"></i><span>Home</span>';

    actions.append(user, home);
    if (legacyLogout || csrfInput) {
      const logoutForm = document.createElement('form');
      logoutForm.className = 'cc-workspace-logout-form';
      logoutForm.method = 'post';
      logoutForm.action = legacyLogout ? (legacyLogout.getAttribute('action') || '/logout') : '/logout';
      const token = legacyLogout?.querySelector('input[name="_csrf"]') || csrfInput;
      if (token) logoutForm.appendChild(token.cloneNode(true));
      const logoutButton = document.createElement('button');
      logoutButton.type = 'submit';
      logoutButton.className = 'cc-workspace-logout';
      logoutButton.innerHTML = '<i data-lucide="log-out" aria-hidden="true"></i><span>Logout</span>';
      logoutForm.appendChild(logoutButton);
      actions.appendChild(logoutForm);
    }

    inner.append(brand, toggle, nav, actions);
    header.appendChild(inner);
    if (legacyNav) legacyNav.remove();
    document.body.prepend(header);

    toggle.addEventListener('click', () => setWorkspaceMenuOpen(!nav.classList.contains('is-open')));
    nav.querySelectorAll('a').forEach(link => link.addEventListener('click', () => setWorkspaceMenuOpen(false)));
    document.addEventListener('keydown', event => { if (event.key === 'Escape') setWorkspaceMenuOpen(false); });
    window.addEventListener('resize', () => {
      if (!window.matchMedia('(max-width: 760px)').matches) setWorkspaceMenuOpen(false);
    }, { passive: true });
  }

  function setWorkspaceMenuOpen(open) {
    const nav = document.querySelector('.cc-workspace-header:not(.cc-workspace-header--admin) .cc-workspace-nav');
    const toggle = document.querySelector('.cc-workspace-header:not(.cc-workspace-header--admin) .cc-workspace-menu-toggle');
    if (!nav || !toggle) return;
    nav.classList.toggle('is-open', Boolean(open));
    toggle.setAttribute('aria-expanded', String(Boolean(open)));
    toggle.setAttribute('aria-label', open ? 'Close navigation' : 'Open navigation');
    toggle.innerHTML = '<i data-lucide="' + (open ? 'x' : 'menu') + '" aria-hidden="true"></i>';
    refreshIcons();
  }

  function enhancePasswordFields() {
    document.querySelectorAll('.cc-password-wrap').forEach(wrap => {
      const input = wrap.querySelector('input[type="password"], input[type="text"]');
      const button = wrap.querySelector('.cc-password-toggle');
      if (!input || !button || button.dataset.ccBound === 'true') return;
      button.dataset.ccBound = 'true';
      button.addEventListener('click', () => {
        const show = input.type === 'password';
        input.type = show ? 'text' : 'password';
        button.textContent = show ? 'HIDE' : 'SHOW';
        button.setAttribute('aria-label', show ? 'Hide password' : 'Show password');
      });
    });
  }

  function initPublicMenu() {
    const toggle = document.querySelector('.cc-mobile-menu-toggle');
    const menu = document.getElementById('cc-public-menu');
    if (!toggle || !menu) return;
    toggle.addEventListener('click', () => {
      const open = menu.classList.toggle('is-open');
      toggle.setAttribute('aria-expanded', String(open));
      toggle.setAttribute('aria-label', open ? 'Close menu' : 'Open menu');
      toggle.innerHTML = '<i data-lucide="' + (open ? 'x' : 'menu') + '"></i>';
      refreshIcons();
    });
    menu.querySelectorAll('a').forEach(link => link.addEventListener('click', () => {
      menu.classList.remove('is-open');
      toggle.setAttribute('aria-expanded', 'false');
      toggle.setAttribute('aria-label', 'Open menu');
      toggle.innerHTML = '<i data-lucide="menu"></i>';
      refreshIcons();
    }));
  }

  function initProcessCarousel() {
    const root = document.querySelector('[data-cc-carousel]');
    if (!root) return;
    const viewport = root.querySelector('[data-cc-carousel-viewport]');
    const track = root.querySelector('[data-cc-carousel-track]');
    const pagination = root.querySelector('[data-cc-carousel-pagination]');
    const previousButton = document.querySelector('.cc-swiper-prev');
    const nextButton = document.querySelector('.cc-swiper-next');
    const interactionRegion = root.closest('.cc-process-section') || root;
    if (!viewport || !track || !pagination) return;

    const originals = Array.from(track.querySelectorAll('[data-cc-carousel-slide]'));
    if (originals.length < 2 || root.dataset.ccCarouselReady === 'true') return;
    root.dataset.ccCarouselReady = 'true';

    const total = originals.length;
    const reducedMotionQuery = window.matchMedia ? window.matchMedia('(prefers-reduced-motion: reduce)') : null;
    let reduced = Boolean(reducedMotionQuery && reducedMotionQuery.matches);
    const autoplayDelay = 4600;
    let transitionDuration = reduced ? 0 : 620;
    let activeIndex = 0;
    let isMoving = false;
    let moveQueue = [];
    let autoplayTimer = null;
    let manualResumeTimer = null;
    const pauseReasons = new Set();

    // Duplicate only the existing process cards to create a seamless cyclic track.
    originals.forEach(slide => {
      const clone = slide.cloneNode(true);
      clone.removeAttribute('id');
      clone.dataset.ccCarouselClone = 'true';
      clone.setAttribute('aria-hidden', 'true');
      clone.querySelectorAll('[id]').forEach(node => node.removeAttribute('id'));
      track.appendChild(clone);
    });

    const visibleCount = () => {
      if (window.matchMedia && window.matchMedia('(max-width: 700px)').matches) return 1;
      if (window.matchMedia && window.matchMedia('(max-width: 980px)').matches) return 2;
      return 3;
    };

    const slideStep = () => {
      const first = track.firstElementChild;
      if (!first) return 0;
      const trackStyle = window.getComputedStyle(track);
      const gap = parseFloat(trackStyle.columnGap || trackStyle.gap || '0') || 0;
      return first.getBoundingClientRect().width + gap;
    };

    const updateAccessibleSlides = () => {
      const visible = visibleCount();
      Array.from(track.children).forEach((slide, position) => {
        const isVisible = position < visible;
        slide.setAttribute('aria-hidden', String(!isVisible));
        slide.setAttribute('aria-label', `Process card ${((activeIndex + position) % total) + 1} of ${total}`);
        slide.querySelectorAll('a,button,[tabindex]').forEach(control => {
          if (!isVisible) control.setAttribute('tabindex', '-1');
          else control.removeAttribute('tabindex');
        });
      });
    };

    const updatePagination = () => {
      pagination.querySelectorAll('button').forEach((dot, index) => {
        const active = index === activeIndex;
        dot.classList.toggle('is-active', active);
        dot.setAttribute('aria-pressed', String(active));
        if (active) dot.setAttribute('aria-current', 'true');
        else dot.removeAttribute('aria-current');
      });
      updateAccessibleSlides();
    };

    originals.forEach((slide, index) => {
      const dot = document.createElement('button');
      dot.type = 'button';
      dot.className = 'cc-carousel-dot';
      dot.setAttribute('aria-label', `Show process step ${index + 1}`);
      dot.setAttribute('aria-pressed', String(index === 0));
      dot.addEventListener('click', () => {
        const forward = (index - activeIndex + total) % total;
        const backward = (activeIndex - index + total) % total;
        const direction = forward <= backward ? 1 : -1;
        const count = Math.min(forward, backward);
        if (!count) return;
        pauseForManualInteraction();
        for (let step = 0; step < count; step++) moveQueue.push(direction);
        runMoveQueue();
      });
      pagination.appendChild(dot);
    });

    function stopAutoplay() {
      if (autoplayTimer !== null) {
        window.clearTimeout(autoplayTimer);
        autoplayTimer = null;
      }
    }

    function scheduleAutoplay() {
      stopAutoplay();
      if (reduced || document.hidden || pauseReasons.size || isMoving || moveQueue.length) return;
      autoplayTimer = window.setTimeout(() => {
        autoplayTimer = null;
        moveQueue.push(1);
        runMoveQueue();
      }, autoplayDelay);
    }

    function pauseForManualInteraction() {
      pauseReasons.add('manual');
      stopAutoplay();
      if (manualResumeTimer !== null) window.clearTimeout(manualResumeTimer);
      manualResumeTimer = window.setTimeout(() => {
        manualResumeTimer = null;
        pauseReasons.delete('manual');
        scheduleAutoplay();
      }, autoplayDelay);
    }

    function finishMove(direction) {
      if (direction > 0) {
        track.appendChild(track.firstElementChild);
        activeIndex = (activeIndex + 1) % total;
      } else {
        // Previous movement prepositions the last card before animating right.
        activeIndex = (activeIndex - 1 + total) % total;
      }
      track.style.transition = 'none';
      track.style.transform = 'translate3d(0,0,0)';
      isMoving = false;
      updatePagination();
      if (moveQueue.length) runMoveQueue();
      else scheduleAutoplay();
    }

    function runMoveQueue() {
      if (isMoving || !moveQueue.length) return;
      const direction = moveQueue.shift();
      const distance = slideStep();
      if (!distance) { moveQueue = []; return; }
      isMoving = true;

      if (transitionDuration === 0) {
        if (direction < 0) track.insertBefore(track.lastElementChild, track.firstElementChild);
        finishMove(direction);
        return;
      }

      const onTransitionEnd = event => {
        if (event.target !== track || event.propertyName !== 'transform') return;
        track.removeEventListener('transitionend', onTransitionEnd);
        finishMove(direction);
      };
      track.addEventListener('transitionend', onTransitionEnd);
      track.style.transition = `transform ${transitionDuration}ms cubic-bezier(.22,.61,.36,1)`;

      if (direction > 0) {
        requestAnimationFrame(() => { track.style.transform = `translate3d(-${distance}px,0,0)`; });
      } else {
        track.style.transition = 'none';
        track.insertBefore(track.lastElementChild, track.firstElementChild);
        track.style.transform = `translate3d(-${distance}px,0,0)`;
        // Force the starting offset to be committed before sliding back to zero.
        track.getBoundingClientRect();
        requestAnimationFrame(() => {
          track.style.transition = `transform ${transitionDuration}ms cubic-bezier(.22,.61,.36,1)`;
          track.style.transform = 'translate3d(0,0,0)';
        });
      }
    }

    const manualMove = direction => {
      pauseForManualInteraction();
      moveQueue.push(direction);
      runMoveQueue();
    };
    previousButton?.addEventListener('click', () => manualMove(-1));
    nextButton?.addEventListener('click', () => manualMove(1));

    interactionRegion.addEventListener('keydown', event => {
      if (event.key === 'ArrowLeft') { event.preventDefault(); manualMove(-1); }
      if (event.key === 'ArrowRight') { event.preventDefault(); manualMove(1); }
    });

    let pointerStart = null;
    let suppressClick = false;
    viewport.addEventListener('pointerdown', event => {
      if (event.target.closest('a,button')) return;
      pointerStart = { x: event.clientX, y: event.clientY, id: event.pointerId };
    }, { passive: true });
    viewport.addEventListener('pointerup', event => {
      if (!pointerStart || pointerStart.id !== event.pointerId) return;
      const deltaX = event.clientX - pointerStart.x;
      const deltaY = event.clientY - pointerStart.y;
      pointerStart = null;
      if (Math.abs(deltaX) > 42 && Math.abs(deltaX) > Math.abs(deltaY) * 1.15) {
        suppressClick = true;
        manualMove(deltaX < 0 ? 1 : -1);
        window.setTimeout(() => { suppressClick = false; }, 0);
      }
    }, { passive: true });
    viewport.addEventListener('pointercancel', () => { pointerStart = null; }, { passive: true });
    viewport.addEventListener('click', event => {
      if (!suppressClick) return;
      event.preventDefault();
      event.stopImmediatePropagation();
    }, true);

    interactionRegion.addEventListener('mouseenter', () => { pauseReasons.add('hover'); stopAutoplay(); });
    interactionRegion.addEventListener('mouseleave', () => { pauseReasons.delete('hover'); scheduleAutoplay(); });
    interactionRegion.addEventListener('focusin', () => { pauseReasons.add('focus'); stopAutoplay(); });
    interactionRegion.addEventListener('focusout', event => {
      if (!interactionRegion.contains(event.relatedTarget)) { pauseReasons.delete('focus'); scheduleAutoplay(); }
    });
    document.addEventListener('visibilitychange', () => {
      if (document.hidden) { pauseReasons.add('hidden'); stopAutoplay(); }
      else { pauseReasons.delete('hidden'); scheduleAutoplay(); }
    });
    window.addEventListener('resize', updateAccessibleSlides, { passive: true });

    if (reducedMotionQuery && typeof reducedMotionQuery.addEventListener === 'function') {
      reducedMotionQuery.addEventListener('change', event => {
        reduced = event.matches;
        transitionDuration = reduced ? 0 : 620;
        if (reduced) stopAutoplay();
        else scheduleAutoplay();
      });
    }

    updatePagination();
    scheduleAutoplay();
  }

  function initMotion() {
    if (reducedMotion || !document.querySelector('.cc-public-page, .cc-auth-page, .cc-has-sidebar')) return;
    const start = () => {
      if (!window.gsap) return;
      if (window.ScrollTrigger) window.gsap.registerPlugin(window.ScrollTrigger);
      const gsap = window.gsap;
      const hero = document.querySelector('.cc-home-hero');
      if (hero) {
        gsap.from(hero.querySelectorAll('.cc-hero-kicker,.cc-hero-title,.cc-hero-copy,.cc-hero-actions'), {
          y: 22, opacity: 0, duration: .85, stagger: .12, ease: 'power2.out', clearProps: 'all'
        });
      }
      const revealItems = gsap.utils.toArray('.cc-intro-section > *, .cc-process-section .cc-section-heading-row, .cc-step-card, .cc-community-card, .cc-commitment-copy, .cc-access-section > *, .cc-auth-card, .cc-workspace-header');
      revealItems.forEach(item => {
        if (window.ScrollTrigger && item.getBoundingClientRect().top > window.innerHeight * .92) {
          gsap.from(item, { y: 20, opacity: 0, duration: .65, ease: 'power2.out', scrollTrigger: { trigger: item, start: 'top 88%', once: true } });
        } else if (!hero || !hero.contains(item)) {
          gsap.from(item, { y: 12, opacity: 0, duration: .55, ease: 'power2.out', clearProps: 'all' });
        }
      });
    };
    if (window.gsap) { start(); return; }
    loadScript('cc-gsap', 'https://cdn.jsdelivr.net/npm/gsap@3.15.0/dist/gsap.min.js')
      .then(() => loadScript('cc-gsap-scrolltrigger', 'https://cdn.jsdelivr.net/npm/gsap@3.15.0/dist/ScrollTrigger.min.js'))
      .then(start)
      .catch(() => { /* No animation is required for core page operation. */ });
  }

  function initSweetAlertConfirmations() {
    document.addEventListener('submit', async event => {
      const form = event.target.closest('form[data-cc-confirm]');
      if (!form || form.dataset.ccConfirmed === 'true') return;
      event.preventDefault();
      const submitter = event.submitter;
      const message = form.dataset.ccConfirm || 'Are you sure you want to continue?';
      let confirmed = false;
      try {
        if (!window.Swal) await loadScript('cc-sweetalert2', 'https://cdn.jsdelivr.net/npm/sweetalert2@11.26.26/dist/sweetalert2.all.min.js');
        if (window.Swal) {
          const result = await window.Swal.fire({
            title: 'Please confirm', text: message, icon: 'question',
            showCancelButton: true, confirmButtonText: 'Yes, continue', cancelButtonText: 'Go back',
            reverseButtons: true, confirmButtonColor: '#FF5845', cancelButtonColor: '#164C38',
            focusCancel: true
          });
          confirmed = result.isConfirmed;
        } else {
          confirmed = window.confirm(message);
        }
      } catch (_) {
        confirmed = window.confirm(message);
      }
      if (confirmed) {
        form.dataset.ccConfirmed = 'true';
        if (typeof form.requestSubmit === 'function') form.requestSubmit(submitter || undefined);
        else form.submit();
      }
    }, true);
  }

  function addPageClass() {
    if (path === '/login' || path === '/signup') document.body.classList.add('cc-auth-page');
  }

  function init() {
    addPageClass();
    makeWorkspaceTopbar();
    enhancePasswordFields();
    initPublicMenu();
    initProcessCarousel();
    initSweetAlertConfirmations();
    loadLucide().then(refreshIcons).catch(() => { /* Icons are decorative; text navigation remains available. */ });
    initMotion();
  }

  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', init, { once: true });
  else init();
})();
