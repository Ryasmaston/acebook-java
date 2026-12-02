(function () {
    var button = document.getElementById('theme-toggle');
    if (!button) return;

    function apply(isDark) {
        document.documentElement.classList.toggle('dark', isDark);
        button.setAttribute('aria-pressed', String(isDark));
        button.setAttribute('aria-label', isDark ? 'Switch to light mode' : 'Switch to dark mode');
    }

    apply(document.documentElement.classList.contains('dark'));

    button.addEventListener('click', function () {
        var isDark = !document.documentElement.classList.contains('dark');
        apply(isDark);
        try { localStorage.setItem('theme', isDark ? 'dark' : 'light'); } catch (e) {}
    });
})();