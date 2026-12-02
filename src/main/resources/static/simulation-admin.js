(() => {
    const dialog = document.getElementById('generate-simulation-dialog');
    const emailInput = document.getElementById('simulation-learner-email');
    const recipient = document.getElementById('generate-simulation-recipient');
    if (!(dialog instanceof HTMLDialogElement) || !(emailInput instanceof HTMLInputElement)
            || !(recipient instanceof HTMLElement)) {
        return;
    }

    document.querySelectorAll('.generate-simulation-button').forEach((button) => {
        button.addEventListener('click', () => {
            const email = button.getAttribute('data-learner-email');
            if (!email) {
                return;
            }
            emailInput.value = email;
            recipient.textContent = `Choose a certification exam and the percentage of answers to pre-fill correctly for ${email}.`;
            dialog.showModal();
        });
    });

    document.getElementById('cancel-generate-simulation')?.addEventListener('click', () => dialog.close());
    dialog.addEventListener('click', (event) => {
        if (event.target === dialog) {
            dialog.close();
        }
    });
})();
