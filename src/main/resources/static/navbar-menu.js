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
