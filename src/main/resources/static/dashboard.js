(() => {
    const dialog = document.getElementById('start-exam-dialog');
    const openButton = document.getElementById('start-exam-button');
    if (!dialog || !openButton) return;

    openButton.addEventListener('click', () => dialog.showModal());
    document.getElementById('cancel-start-exam').addEventListener('click', () => dialog.close());
    dialog.addEventListener('click', event => {
        if (event.target === dialog) dialog.close();
    });
})();
