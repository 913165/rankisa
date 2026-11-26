(() => {
    const root = document.documentElement;
    const toggle = document.querySelector('.theme-toggle');
    const storageKey = 'rankisa-theme';

    function applyTheme(theme) {
        root.dataset.theme = theme;
        if (!toggle) return;
        const isDark = theme === 'dark';
        toggle.setAttribute('aria-label', `Switch to ${isDark ? 'light' : 'dark'} theme`);
        toggle.setAttribute('title', `Switch to ${isDark ? 'light' : 'dark'} theme`);
        toggle.querySelector('.theme-icon').textContent = isDark ? '☀' : '☾';
        toggle.querySelector('.theme-label').textContent = isDark ? 'Light' : 'Dark';
    }

    let savedTheme;
    try {
        savedTheme = window.localStorage.getItem(storageKey);
    } catch (error) {
        savedTheme = null;
    }
    applyTheme(savedTheme === 'dark' ? 'dark' : 'light');

    if (toggle) {
        toggle.addEventListener('click', () => {
            const theme = root.dataset.theme === 'dark' ? 'light' : 'dark';
            applyTheme(theme);
            try {
                window.localStorage.setItem(storageKey, theme);
            } catch (error) {
                // Theme still applies for this page when browser storage is unavailable.
            }
        });
    }
})();
