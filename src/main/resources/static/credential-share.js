(() => {
    document.querySelectorAll("[data-copy-credential]").forEach(button => {
        const label = button.textContent;
        button.addEventListener("click", async () => {
            try {
                await navigator.clipboard.writeText(button.dataset.copyCredential);
                button.textContent = "Copied";
            } catch (error) {
                button.textContent = "Copy the link above";
            }
            window.setTimeout(() => {
                button.textContent = label;
            }, 2000);
        });
    });
})();
