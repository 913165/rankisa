(() => {
    document.querySelectorAll('.attempt-exam-select').forEach((select) => {
        if (!(select instanceof HTMLSelectElement)) {
            return;
        }

        const row = select.closest('.attempt-cell-controls');
        const maxAttempts = row?.querySelector('.attempt-max-input');
        if (!(maxAttempts instanceof HTMLInputElement)) {
            return;
        }

        const updateLimit = () => {
            const currentLimit = select.selectedOptions[0]?.dataset.maxAttempts;
            if (currentLimit) {
                maxAttempts.value = currentLimit;
            }
        };

        select.addEventListener('change', updateLimit);
        updateLimit();
    });
})();
