(() => {
    const menus = Array.from(document.querySelectorAll('.top-nav .nav-menu'));
    if (menus.length === 0) return;

    document.addEventListener('click', event => {
        const clickedMenu = event.target instanceof Element
            ? event.target.closest('.top-nav .nav-menu')
            : null;
        menus.forEach(menu => {
            if (!clickedMenu || menu !== clickedMenu) {
                menu.removeAttribute('open');
            }
        }, true);
    });

    document.addEventListener('toggle', event => {
        const openedMenu = event.target;
        if (!(openedMenu instanceof HTMLDetailsElement)
                || !openedMenu.matches('.top-nav .nav-menu')
                || !openedMenu.open) {
            return;
        }
        menus.forEach(menu => {
            if (menu !== openedMenu) {
                menu.removeAttribute('open');
            }
        });
    }, true);

    document.addEventListener('keydown', event => {
        if (event.key !== 'Escape') return;
        const openMenu = menus.find(menu => menu.open);
        if (!openMenu) return;
        openMenu.removeAttribute('open');
        openMenu.querySelector('summary').focus();
    });
})();
