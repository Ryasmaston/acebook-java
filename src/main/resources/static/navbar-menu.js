(() => {
    const button = document.getElementById('nav-account-button');
    const menu = document.getElementById('nav-account-menu');
    if (!button || !menu) return;

    function openMenu() {
        menu.hidden = false;
        button.setAttribute('aria-expanded', 'true');
    }

    function closeMenu() {
        menu.hidden = true;
        button.setAttribute('aria-expanded', 'false');
    }

    button.addEventListener('click', () => (menu.hidden ? openMenu() : closeMenu()));

    document.addEventListener('click', event => {
        if (!menu.hidden && !menu.contains(event.target) && !button.contains(event.target)) closeMenu();
    });

    document.addEventListener('keydown', event => {
        if (event.key === 'Escape' && !menu.hidden) {
            closeMenu();
            button.focus();
        }
    });
})();

(() => {
    const link = document.getElementById('nav-friends');
    const badge = document.getElementById('nav-friends-badge');
    if (!link || !badge) return;

    async function refresh() {
        try {
            const response = await fetch('/friends/requests/incoming');
            if (!response.ok) return;
            const count = (await response.json()).length;
            badge.hidden = count === 0;
            badge.textContent = count > 9 ? '9+' : String(count);
            link.setAttribute('aria-label', count
                ? `Friends, ${count} pending request${count === 1 ? '' : 's'}`
                : 'Friends');
            link.href = count ? '/friends-page#requests' : '/friends-page';
        } catch (error) {
            console.error('Could not load friend requests:', error);
        }
    }

    document.addEventListener('friends:changed', refresh);
    refresh();
})();
