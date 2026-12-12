/**
 * LibraSphere Shared SaaS Layout, Navigation, Theme, Toasts & Modals
 */
const UI = (() => {
  const ICONS = {
    dashboard: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="7" height="9" rx="1"/><rect x="14" y="3" width="7" height="5" rx="1"/><rect x="14" y="12" width="7" height="9" rx="1"/><rect x="3" y="16" width="7" height="5" rx="1"/></svg>',
    books: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 19.5A2.5 2.5 0 0 1 6.5 17H20"/><path d="M6.5 2H20v20H6.5A2.5 2.5 0 0 1 4 19.5v-15A2.5 2.5 0 0 1 6.5 2z"/></svg>',
    plus: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="9"/><path d="M12 8v8M8 12h8"/></svg>',
    inventory: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16Z"/><path d="m3.3 7 8.7 5 8.7-5"/><path d="M12 22V12"/></svg>',
    members: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M22 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>',
    issue: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M5 12h14"/><path d="m12 5 7 7-7 7"/></svg>',
    returnBook: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M19 12H5"/><path d="m12 19-7-7 7-7"/></svg>',
    loans: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 3"/></svg>',
    reserve: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="m19 21-7-4-7 4V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2v16z"/></svg>',
    fines: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="9"/><path d="M14.5 9a2.5 2.5 0 0 0-5 0c0 2.5 5 1.5 5 4a2.5 2.5 0 0 1-5 0"/><path d="M12 6v12"/></svg>',
    reports: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 3v18h18"/><path d="m19 9-5 5-4-4-3 3"/></svg>',
    bell: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9"/><path d="M10.3 21a1.94 1.94 0 0 0 3.4 0"/></svg>',
    settings: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>',
    profile: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="8" r="4"/><path d="M20 21a8 8 0 1 0-16 0"/></svg>',
    sun: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" width="18" height="18"><circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M4.93 4.93l1.41 1.41M17.66 17.66l1.41 1.41M2 12h2M20 12h2M6.34 17.66l-1.41 1.41M19.07 4.93l-1.41 1.41"/></svg>',
    moon: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" width="18" height="18"><path d="M12 3a6 6 0 0 0 9 9 9 9 0 1 1-9-9Z"/></svg>'
  };

  function applyTheme(theme) {
    document.documentElement.setAttribute('data-theme', theme);
    localStorage.setItem('librasphere_theme', theme);
    const btn = document.getElementById('themeToggleBtn');
    if (btn) {
      btn.innerHTML = theme === 'dark' ? ICONS.sun : ICONS.moon;
      btn.title = theme === 'dark' ? 'Switch to light theme' : 'Switch to dark theme';
    }
  }

  function initTheme() {
    const saved = localStorage.getItem('librasphere_theme') || 'light';
    applyTheme(saved);
  }

  function toggleTheme() {
    const cur = document.documentElement.getAttribute('data-theme') || 'light';
    applyTheme(cur === 'dark' ? 'light' : 'dark');
  }

  function ensureToastContainer() {
    let stack = document.getElementById('toastStack');
    if (!stack) {
      stack = document.createElement('div');
      stack.id = 'toastStack';
      stack.className = 'toast-stack';
      document.body.appendChild(stack);
    }
    return stack;
  }

  function toast(title, message = '', type = 'info') {
    const stack = ensureToastContainer();
    const el = document.createElement('div');
    el.className = `toast ${type}`;
    el.innerHTML = `
      <div>
        <div class="toast-title">${escapeHtml(title)}</div>
        ${message ? `<div class="toast-msg">${escapeHtml(message)}</div>` : ''}
      </div>
      <button class="btn btn-sm btn-secondary" style="padding:2px 7px" aria-label="Close">&times;</button>
    `;
    el.querySelector('button').onclick = () => el.remove();
    stack.appendChild(el);
    setTimeout(() => { if (el.isConnected) el.remove(); }, 4600);
  }

  function confirmDialog({ title, message, confirmText = 'Confirm', danger = false }) {
    return new Promise((resolve) => {
      const backdrop = document.createElement('div');
      backdrop.className = 'modal-backdrop open';
      backdrop.innerHTML = `
        <div class="modal-panel" style="max-width:440px">
          <div class="modal-header">
            <h3 class="modal-title">${escapeHtml(title)}</h3>
          </div>
          <div class="modal-body">
            <p style="margin:0;color:var(--text-secondary)">${escapeHtml(message)}</p>
          </div>
          <div class="modal-footer">
            <button type="button" class="btn btn-secondary" data-cancel>Cancel</button>
            <button type="button" class="btn ${danger ? 'btn-danger' : 'btn-primary'}" data-confirm>${escapeHtml(confirmText)}</button>
          </div>
        </div>
      `;
      document.body.appendChild(backdrop);
      const cleanup = (val) => { backdrop.remove(); resolve(val); };
      backdrop.querySelector('[data-cancel]').onclick = () => cleanup(false);
      backdrop.querySelector('[data-confirm]').onclick = () => cleanup(true);
      backdrop.addEventListener('click', (e) => { if (e.target === backdrop) cleanup(false); });
    });
  }

  function escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }

  function formatDate(iso) {
    if (!iso) return '—';
    const d = new Date(iso);
    if (Number.isNaN(d.getTime())) return String(iso);
    return d.toLocaleDateString(undefined, { year: 'numeric', month: 'short', day: 'numeric' });
  }

  function formatDateTime(iso) {
    if (!iso) return '—';
    const d = new Date(iso);
    if (Number.isNaN(d.getTime())) return String(iso);
    return d.toLocaleString(undefined, { year: 'numeric', month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' });
  }

  function formatMoney(val) {
    const num = Number(val || 0);
    return '$' + num.toFixed(2);
  }

  function statusBadge(status) {
    const s = String(status || '').toUpperCase();
    const map = {
      AVAILABLE: 'badge-success',
      ACTIVE: 'badge-success',
      RETURNED: 'badge-success',
      PAID: 'badge-success',
      COMPLETED: 'badge-success',
      READY_FOR_PICKUP: 'badge-info',
      ISSUED: 'badge-info',
      WAITING: 'badge-warning',
      RESERVED: 'badge-warning',
      PARTIALLY_PAID: 'badge-warning',
      SUSPENDED: 'badge-warning',
      OVERDUE: 'badge-danger',
      UNPAID: 'badge-danger',
      EXPIRED: 'badge-danger',
      LOST: 'badge-danger',
      DAMAGED: 'badge-danger',
      CANCELLED: 'badge-neutral',
      WAIVED: 'badge-neutral'
    };
    const cls = map[s] || 'badge-neutral';
    return `<span class="badge ${cls}">${escapeHtml(s.replace(/_/g, ' '))}</span>`;
  }

  function renderPagination(container, pageData, onPageChange) {
    if (!container) return;
    if (!pageData || pageData.totalElements === 0) {
      container.innerHTML = '';
      return;
    }
    const start = pageData.page * pageData.size + 1;
    const end = Math.min((pageData.page + 1) * pageData.size, pageData.totalElements);
    container.innerHTML = `
      <div class="pagination-info">Showing <strong>${start}-${end}</strong> of <strong>${pageData.totalElements}</strong></div>
      <div class="pagination-controls">
        <button class="btn btn-sm btn-secondary" ${pageData.first ? 'disabled' : ''} data-page="${pageData.page - 1}">Previous</button>
        <span class="btn btn-sm btn-secondary" style="cursor:default">Page ${pageData.page + 1} / ${Math.max(1, pageData.totalPages)}</span>
        <button class="btn btn-sm btn-secondary" ${pageData.last ? 'disabled' : ''} data-page="${pageData.page + 1}">Next</button>
      </div>
    `;
    container.querySelectorAll('button[data-page]').forEach(btn => {
      btn.addEventListener('click', () => {
        if (!btn.disabled) onPageChange(Number(btn.dataset.page));
      });
    });
  }

  function getPrimaryRole(user) {
    const roles = user?.roles || [];
    if (roles.includes('ROLE_ADMIN')) return 'ADMIN';
    if (roles.includes('ROLE_LIBRARIAN')) return 'LIBRARIAN';
    if (roles.includes('ROLE_MEMBER')) return 'MEMBER';
    return 'GUEST';
  }

  function getHomeUrl(user) {
    const role = getPrimaryRole(user);
    if (role === 'ADMIN') return '/admin/dashboard.html';
    if (role === 'LIBRARIAN') return '/librarian/dashboard.html';
    if (role === 'MEMBER') return '/member/dashboard.html';
    return '/catalog.html';
  }

  function buildNavItems(role) {
    const commonExplore = [
      { label: 'Book Catalog', href: '/catalog.html', icon: ICONS.books }
    ];

    if (role === 'ADMIN') {
      return [
        { section: 'Overview', items: [
          { label: 'Admin Dashboard', href: '/admin/dashboard.html', icon: ICONS.dashboard },
          { label: 'Reports & Analytics', href: '/admin/reports.html', icon: ICONS.reports }
        ]},
        { section: 'Catalog & Inventory', items: [
          ...commonExplore,
          { label: 'Book Inventory', href: '/admin/inventory.html', icon: ICONS.inventory },
          { label: 'Add Book', href: '/admin/add-book.html', icon: ICONS.plus }
        ]},
        { section: 'Circulation & Members', items: [
          { label: 'Members', href: '/admin/members.html', icon: ICONS.members },
          { label: 'Issue Book', href: '/librarian/issue-book.html', icon: ICONS.issue },
          { label: 'Return Book', href: '/librarian/return-book.html', icon: ICONS.returnBook },
          { label: 'Loan History', href: '/librarian/loans.html', icon: ICONS.loans },
          { label: 'Reservations', href: '/librarian/reservations.html', icon: ICONS.reserve },
          { label: 'Fine Management', href: '/librarian/fines.html', icon: ICONS.fines }
        ]},
        { section: 'Administration', items: [
          { label: 'Notifications', href: '/notifications.html', icon: ICONS.bell },
          { label: 'Settings & Users', href: '/admin/settings.html', icon: ICONS.settings },
          { label: 'My Profile', href: '/profile.html', icon: ICONS.profile }
        ]}
      ];
    }

    if (role === 'LIBRARIAN') {
      return [
        { section: 'Circulation Desk', items: [
          { label: 'Librarian Dashboard', href: '/librarian/dashboard.html', icon: ICONS.dashboard },
          { label: 'Issue Book', href: '/librarian/issue-book.html', icon: ICONS.issue },
          { label: 'Return Book', href: '/librarian/return-book.html', icon: ICONS.returnBook },
          { label: 'Loan History', href: '/librarian/loans.html', icon: ICONS.loans },
          { label: 'Reservations', href: '/librarian/reservations.html', icon: ICONS.reserve },
          { label: 'Fine Management', href: '/librarian/fines.html', icon: ICONS.fines }
        ]},
        { section: 'Catalog & Members', items: [
          ...commonExplore,
          { label: 'Book Inventory', href: '/admin/inventory.html', icon: ICONS.inventory },
          { label: 'Add Book', href: '/admin/add-book.html', icon: ICONS.plus },
          { label: 'Members', href: '/admin/members.html', icon: ICONS.members },
          { label: 'Reports & Export', href: '/admin/reports.html', icon: ICONS.reports }
        ]},
        { section: 'Account', items: [
          { label: 'Notifications', href: '/notifications.html', icon: ICONS.bell },
          { label: 'My Profile', href: '/profile.html', icon: ICONS.profile }
        ]}
      ];
    }

    return [
      { section: 'My Library', items: [
        { label: 'Member Dashboard', href: '/member/dashboard.html', icon: ICONS.dashboard },
        ...commonExplore,
        { label: 'My Reservations', href: '/librarian/reservations.html', icon: ICONS.reserve },
        { label: 'My Loan History', href: '/librarian/loans.html', icon: ICONS.loans },
        { label: 'My Fines', href: '/librarian/fines.html', icon: ICONS.fines }
      ]},
      { section: 'Account', items: [
        { label: 'Notifications', href: '/notifications.html', icon: ICONS.bell },
        { label: 'Profile & Password', href: '/profile.html', icon: ICONS.profile }
      ]}
    ];
  }

  async function initAppShell({ pageTitle, allowedRoles = null, requireAuth = true }) {
    initTheme();
    let user = null;
    try {
      user = await Api.get('/api/v1/auth/me', { skipAuthRedirect: !requireAuth });
    } catch (e) {
      if (requireAuth) {
        window.location.href = '/login.html';
        return null;
      }
    }

    if (requireAuth && !user) {
      window.location.href = '/login.html';
      return null;
    }

    const role = getPrimaryRole(user);
    if (allowedRoles && user && !allowedRoles.some(r => user.roles.includes(r))) {
      window.location.href = '/access-denied.html';
      return null;
    }

    const shell = document.getElementById('appShell');
    if (!shell) return user;

    const currentPath = window.location.pathname;
    const sections = user ? buildNavItems(role) : [
      { section: 'Explore', items: [
        { label: 'Home', href: '/index.html', icon: ICONS.dashboard },
        { label: 'Book Catalog', href: '/catalog.html', icon: ICONS.books }
      ]}
    ];

    const navHtml = sections.map(sec => `
      <div class="nav-section-title">${escapeHtml(sec.section)}</div>
      ${sec.items.map(item => {
        const active = currentPath === item.href ? 'active' : '';
        return `<a class="nav-link ${active}" href="${item.href}">${item.icon}<span>${escapeHtml(item.label)}</span></a>`;
      }).join('')}
    `).join('');

    const initials = user
      ? user.fullName.split(' ').map(p => p[0]).slice(0, 2).join('').toUpperCase()
      : 'GU';

    const sidebar = document.createElement('aside');
    sidebar.className = 'sidebar';
    sidebar.id = 'appSidebar';
    sidebar.innerHTML = `
      <a href="${user ? getHomeUrl(user) : '/index.html'}" class="sidebar-brand" style="color:inherit">
        <div class="brand-mark">L</div>
        <div class="brand-text">
          <span class="brand-name">LibraSphere</span>
          <span class="brand-sub">Smart Library OS</span>
        </div>
      </a>
      <nav class="sidebar-nav">${navHtml}</nav>
      <div class="sidebar-footer">
        ${user ? `Signed in as <strong>${escapeHtml(user.username)}</strong>` : 'Public Catalog Mode'}
      </div>
    `;

    const mainWrap = document.createElement('div');
    mainWrap.className = 'main-wrap';

    const topbar = document.createElement('header');
    topbar.className = 'topbar';
    topbar.innerHTML = `
      <div class="topbar-left">
        <button type="button" class="mobile-menu-btn" id="mobileMenuBtn" aria-label="Toggle Menu">&#9776;</button>
        <h1 class="page-heading">${escapeHtml(pageTitle)}</h1>
      </div>
      <div class="topbar-actions">
        <button type="button" class="icon-btn" id="themeToggleBtn" title="Toggle Theme"></button>
        ${user ? `
          <a href="/notifications.html" class="icon-btn" title="Notifications" id="notifBellBtn">
            ${ICONS.bell}
            <span class="notif-badge" id="notifUnreadBadge" style="display:none">0</span>
          </a>
          <div class="user-pill" id="userMenuTrigger">
            <div class="user-avatar">${escapeHtml(initials)}</div>
            <div class="user-meta">
              <span class="user-name">${escapeHtml(user.fullName)}</span>
              <span class="user-role">${escapeHtml(role)}</span>
            </div>
            <div class="dropdown-menu" id="userDropdown">
              <a class="dropdown-item" href="/profile.html">My Profile</a>
              <a class="dropdown-item" href="/notifications.html">Notifications</a>
              <button type="button" class="dropdown-item danger" id="logoutBtn">Sign Out</button>
            </div>
          </div>
        ` : `
          <a href="/login.html" class="btn btn-sm btn-secondary">Sign In</a>
          <a href="/register.html" class="btn btn-sm btn-primary">Join Library</a>
        `}
      </div>
    `;

    const existingContent = shell.querySelector('.content-container');
    shell.innerHTML = '';
    shell.appendChild(sidebar);
    mainWrap.appendChild(topbar);
    if (existingContent) mainWrap.appendChild(existingContent);
    shell.appendChild(mainWrap);

    applyTheme(localStorage.getItem('librasphere_theme') || 'light');
    document.getElementById('themeToggleBtn')?.addEventListener('click', toggleTheme);
    document.getElementById('mobileMenuBtn')?.addEventListener('click', () => {
      sidebar.classList.toggle('open');
    });

    if (user) {
      const trigger = document.getElementById('userMenuTrigger');
      const dropdown = document.getElementById('userDropdown');
      trigger?.addEventListener('click', (e) => {
        e.stopPropagation();
        dropdown.classList.toggle('open');
      });
      document.addEventListener('click', () => dropdown?.classList.remove('open'));
      document.getElementById('logoutBtn')?.addEventListener('click', async () => {
        try {
          await Api.post('/api/v1/auth/logout', {});
        } finally {
          window.location.href = '/login.html';
        }
      });
      refreshUnreadCount();
    }

    return user;
  }

  async function refreshUnreadCount() {
    try {
      const res = await Api.get('/api/v1/notifications/unread-count', { skipAuthRedirect: true });
      const badge = document.getElementById('notifUnreadBadge');
      if (badge) {
        if (res.unreadCount > 0) {
          badge.textContent = res.unreadCount > 99 ? '99+' : String(res.unreadCount);
          badge.style.display = 'grid';
        } else {
          badge.style.display = 'none';
        }
      }
    } catch (_) {}
  }

  function coverHtml(book) {
    if (book.coverImageUrl) {
      return `<img src="${escapeHtml(book.coverImageUrl)}" alt="${escapeHtml(book.title)} cover">`;
    }
    const accent = book.categoryColor || '#2563eb';
    return `
      <div style="position:absolute;inset:0;background:linear-gradient(145deg,#0b162c 0%,${escapeHtml(accent)} 140%);opacity:0.95"></div>
      <div class="book-cover-fallback">
        <div class="cover-cat">${escapeHtml(book.categoryName || 'Catalog')}</div>
        <div class="cover-title">${escapeHtml(book.title)}</div>
      </div>
    `;
  }

  return {
    initAppShell,
    initTheme,
    toggleTheme,
    toast,
    confirmDialog,
    escapeHtml,
    formatDate,
    formatDateTime,
    formatMoney,
    statusBadge,
    renderPagination,
    getPrimaryRole,
    getHomeUrl,
    refreshUnreadCount,
    coverHtml
  };
})();
