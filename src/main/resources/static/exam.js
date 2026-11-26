(() => {
    const form = document.getElementById('exam-form');
    if (!form) return;

    const cards = [...document.querySelectorAll('.question-card')];
    const previous = document.getElementById('previous-button');
    const next = document.getElementById('next-button');
    const finish = document.getElementById('finish-button');
    const submitDialog = document.getElementById('submit-dialog');
    const submitDialogMessage = document.getElementById('submit-dialog-message');
    const reviewButton = document.getElementById('review-button');
    const reviewDialog = document.getElementById('review-dialog');
    const reviewQuestionGrid = document.getElementById('review-question-grid');
    const reviewSummary = document.getElementById('review-summary');
    const questionNav = document.getElementById('question-nav');
    const progressLabel = document.getElementById('progress-label');
    const answeredLabel = document.getElementById('answered-label');
    const progressFill = document.getElementById('progress-fill');
    const reviewCount = document.getElementById('review-count');
    const timer = document.getElementById('timer');
    const cameraPreview = document.getElementById('camera-preview');
    const cameraStatus = document.getElementById('camera-status');
    const stopCameraButton = document.getElementById('stop-camera-button');
    let activeIndex = 0;
    let submitting = false;
    let cameraStream = null;
    const answerStorageKey = `rankisa-exam-answers-${document.body.dataset.startedAt}`;
    const reviewStorageKey = `rankisa-exam-review-${document.body.dataset.startedAt}`;
    const reviewItems = new Set();

    cards.forEach((card, index) => {
        const button = document.createElement('button');
        button.type = 'button';
        button.className = 'question-nav-item';
        button.textContent = String(index + 1);
        button.setAttribute('aria-label', `Go to question ${index + 1}`);
        button.addEventListener('click', () => goToQuestion(index));
        questionNav.append(button);
    });
    const navItems = [...questionNav.querySelectorAll('.question-nav-item')];
    const reviewDialogItems = cards.map((card, index) => {
        const button = document.createElement('button');
        button.type = 'button';
        button.className = 'review-question-item';
        button.textContent = String(index + 1);
        button.addEventListener('click', () => {
            reviewDialog.close();
            goToQuestion(index);
        });
        reviewQuestionGrid.append(button);
        return button;
    });

    try {
        const savedAnswers = JSON.parse(window.sessionStorage.getItem(answerStorageKey) || '{}');
        for (const [name, value] of Object.entries(savedAnswers)) {
            const input = [...form.querySelectorAll('input[type="radio"]')]
                .find(option => option.name === name && option.value === value);
            if (input) input.checked = true;
        }
    } catch (error) { /* Browser storage may be unavailable; page state still works. */ }
    try {
        JSON.parse(window.sessionStorage.getItem(reviewStorageKey) || '[]')
            .filter(index => Number.isInteger(index) && index >= 0 && index < cards.length)
            .forEach(index => reviewItems.add(index));
    } catch (error) { /* Review markers remain usable for the current page. */ }

    function updateView() {
        cards.forEach((card, index) => card.classList.toggle('is-active', index === activeIndex));
        previous.disabled = activeIndex === 0;
        next.hidden = activeIndex === cards.length - 1;
        progressLabel.textContent = `Question ${activeIndex + 1} of ${cards.length}`;
        const answered = form.querySelectorAll('input[type="radio"]:checked').length;
        answeredLabel.textContent = `${answered} of ${cards.length} answered`;
        progressFill.style.width = `${((activeIndex + 1) / cards.length) * 100}%`;
        const reviewedCount = reviewItems.size;
        reviewCount.textContent = reviewedCount
            ? `${reviewedCount} question${reviewedCount === 1 ? '' : 's'} marked for review`
            : 'No questions marked for review';
        reviewSummary.textContent = `${answered} answered · ${cards.length - answered} unanswered · ${reviewedCount} marked for review`;
        const visibleCount = window.matchMedia('(max-width: 620px)').matches ? 7 : 15;
        const firstVisible = Math.max(0, Math.min(
            activeIndex - Math.floor(visibleCount / 2),
            cards.length - visibleCount
        ));
        cards.forEach((card, index) => {
            const navItem = navItems[index];
            const hasAnswer = card.querySelector('input[type="radio"]:checked') !== null;
            const isReview = reviewItems.has(index);
            navItem.hidden = index < firstVisible || index >= firstVisible + visibleCount;
            navItem.classList.toggle('is-current', index === activeIndex);
            navItem.classList.toggle('is-answered', hasAnswer);
            navItem.classList.toggle('is-review', isReview);
            navItem.setAttribute('aria-current', index === activeIndex ? 'step' : 'false');
            navItem.setAttribute('aria-label', `Question ${index + 1}${hasAnswer ? ', answered' : ', unanswered'}${isReview ? ', marked for review' : ''}`);
            const reviewDialogItem = reviewDialogItems[index];
            reviewDialogItem.classList.toggle('is-answered', hasAnswer);
            reviewDialogItem.classList.toggle('is-unanswered', !hasAnswer);
            reviewDialogItem.classList.toggle('is-review', isReview);
            reviewDialogItem.classList.toggle('is-current', index === activeIndex);
            reviewDialogItem.setAttribute('aria-label', `Question ${index + 1}${hasAnswer ? ', answered' : ', unanswered'}${isReview ? ', marked for review' : ''}`);
            const reviewToggle = card.querySelector('.review-toggle');
            reviewToggle.setAttribute('aria-pressed', String(isReview));
            reviewToggle.setAttribute('aria-label', `${isReview ? 'Remove review mark from' : 'Mark'} question ${index + 1} for review`);
            reviewToggle.classList.toggle('is-marked', isReview);
        });
    }

    function goToQuestion(index) {
        if (index >= 0 && index < cards.length) {
            activeIndex = index;
            updateView();
            window.scrollTo({ top: 0, behavior: 'smooth' });
        }
    }

    previous.addEventListener('click', () => {
        goToQuestion(activeIndex - 1);
    });
    next.addEventListener('click', () => {
        goToQuestion(activeIndex + 1);
    });
    cards.forEach((card, index) => card.querySelector('.review-toggle').addEventListener('click', () => {
        if (reviewItems.has(index)) reviewItems.delete(index);
        else reviewItems.add(index);
        try {
            window.sessionStorage.setItem(reviewStorageKey, JSON.stringify([...reviewItems]));
        } catch (error) {
            // Review markers remain active until the page is closed.
        }
        updateView();
    }));
    reviewButton.addEventListener('click', () => reviewDialog.showModal());
    document.getElementById('close-review').addEventListener('click', () => reviewDialog.close());
    document.getElementById('continue-exam').addEventListener('click', () => reviewDialog.close());
    reviewDialog.addEventListener('click', event => {
        if (event.target === reviewDialog) reviewDialog.close();
    });
    finish.addEventListener('click', () => {
        const unanswered = cards.length - form.querySelectorAll('input[type="radio"]:checked').length;
        const markedForReview = reviewItems.size;
        const details = [];
        if (unanswered) details.push(`${unanswered} question${unanswered === 1 ? '' : 's'} unanswered`);
        if (markedForReview) details.push(`${markedForReview} marked for review`);
        submitDialogMessage.textContent = details.length
            ? `${details.join(' and ')}. If you end the exam, your answers will be submitted and scored now.`
            : 'Your answers will be submitted and scored now. You will not be able to make changes after submission.';
        submitDialog.showModal();
        positionSubmitDialog();
        document.getElementById('cancel-submit').focus();
    });
    document.getElementById('close-submit-dialog').addEventListener('click', () => submitDialog.close());
    document.getElementById('cancel-submit').addEventListener('click', () => submitDialog.close());
    document.getElementById('confirm-submit').addEventListener('click', () => {
        submitDialog.close();
        submitExam();
    });
    stopCameraButton.addEventListener('click', () => {
        stopCamera();
        cameraStatus.textContent = 'Camera turned off.';
    });
    submitDialog.addEventListener('click', event => {
        if (event.target === submitDialog) submitDialog.close();
    });
    makeDialogDraggable(submitDialog, document.getElementById('submit-dialog-drag-handle'));
    form.addEventListener('change', event => {
        if (event.target.matches('input[type="radio"]')) {
            const savedAnswers = {};
            form.querySelectorAll('input[type="radio"]:checked').forEach(input => {
                savedAnswers[input.name] = input.value;
            });
            try {
                window.sessionStorage.setItem(answerStorageKey, JSON.stringify(savedAnswers));
            } catch (error) {
                // Answers remain available in the current page if browser storage is unavailable.
            }
        }
        updateView();
    });
    form.addEventListener('submit', event => {
        if (submitting) return;
        event.preventDefault();
        submitExam();
    });

    function submitExam() {
        if (submitting) return;
        submitting = true;
        stopCamera();
        form.submit();
    }

    function stopCamera() {
        if (cameraStream) {
            cameraStream.getTracks().forEach(track => track.stop());
            cameraStream = null;
        }
        cameraPreview.srcObject = null;
        stopCameraButton.hidden = true;
    }

    async function startCameraPreview() {
        if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
            cameraStatus.textContent = 'Camera unavailable in this browser or connection.';
            return;
        }
        try {
            cameraStream = await navigator.mediaDevices.getUserMedia({ video: true, audio: false });
            cameraPreview.srcObject = cameraStream;
            cameraStatus.textContent = 'Preview is local only; not recorded.';
            stopCameraButton.hidden = false;
            cameraStream.getVideoTracks()[0]?.addEventListener('ended', () => {
                cameraPreview.srcObject = null;
                cameraStatus.textContent = 'Camera turned off.';
                stopCameraButton.hidden = true;
                cameraStream = null;
            }, { once: true });
        } catch (error) {
            cameraStatus.textContent = error.name === 'NotAllowedError'
                ? 'Camera permission denied. The exam can continue.'
                : error.name === 'NotFoundError'
                    ? 'No camera found. The exam can continue.'
                    : 'Camera unavailable. The exam can continue.';
        }
    }

    function positionSubmitDialog() {
        submitDialog.style.left = '';
        submitDialog.style.top = '';
        submitDialog.style.transform = '';
    }

    function makeDialogDraggable(dialog, handle) {
        let dragStart;
        handle.addEventListener('pointerdown', event => {
            if (event.target.closest('button')) return;
            const bounds = dialog.getBoundingClientRect();
            dragStart = {
                pointerId: event.pointerId,
                x: event.clientX,
                y: event.clientY,
                left: bounds.left,
                top: bounds.top
            };
            handle.setPointerCapture(event.pointerId);
            event.preventDefault();
        });
        handle.addEventListener('pointermove', event => {
            if (!dragStart || event.pointerId !== dragStart.pointerId) return;
            const left = dragStart.left + event.clientX - dragStart.x;
            const top = dragStart.top + event.clientY - dragStart.y;
            setDialogPosition(dialog, left, top);
        });
        const stopDragging = event => {
            if (!dragStart || event.pointerId !== dragStart.pointerId) return;
            dragStart = null;
        };
        handle.addEventListener('pointerup', stopDragging);
        handle.addEventListener('pointercancel', stopDragging);
        window.addEventListener('resize', () => {
            if (dialog.open) {
                const bounds = dialog.getBoundingClientRect();
                setDialogPosition(dialog, bounds.left, bounds.top);
            }
        });
    }

    function setDialogPosition(dialog, left, top) {
        const margin = 12;
        const maxLeft = Math.max(margin, window.innerWidth - dialog.offsetWidth - margin);
        const maxTop = Math.max(margin, window.innerHeight - dialog.offsetHeight - margin);
        dialog.style.left = `${Math.min(Math.max(margin, left), maxLeft)}px`;
        dialog.style.top = `${Math.min(Math.max(margin, top), maxTop)}px`;
        dialog.style.transform = 'none';
    }

    const startedAt = Number(document.body.dataset.startedAt);
    const duration = Number(document.body.dataset.duration);
    function updateTimer() {
        const remaining = Math.max(0, duration - (Date.now() - startedAt));
        const minutes = Math.floor(remaining / 60000);
        const seconds = Math.floor((remaining % 60000) / 1000);
        timer.textContent = `${String(minutes).padStart(2, '0')}:${String(seconds).padStart(2, '0')}`;
        timer.classList.toggle('timer-warning', remaining <= 5 * 60 * 1000);
        if (remaining === 0) {
            submitExam();
            return;
        }
        window.setTimeout(updateTimer, 1000);
    }

    updateView();
    updateTimer();
    startCameraPreview();
})();
