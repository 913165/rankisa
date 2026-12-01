(() => {
    const dialog = document.getElementById('start-exam-dialog');
    if (!dialog) return;

    const startButtons = document.querySelectorAll('#start-exam-button, [data-start-action]');
    const startForm = document.getElementById('camera-start-form');
    const enableCameraButton = document.getElementById('enable-start-camera');
    const confirmButton = document.getElementById('confirm-start-exam');
    const preview = document.getElementById('start-camera-preview');
    const status = document.getElementById('start-camera-status');
    let cameraStream = null;

    function stopCamera() {
        cameraStream?.getTracks().forEach(track => track.stop());
        cameraStream = null;
        preview.srcObject = null;
        confirmButton.disabled = true;
        enableCameraButton.hidden = false;
        enableCameraButton.disabled = false;
        enableCameraButton.textContent = 'Turn on camera';
    }

    const questionDetail = dialog.querySelector('[data-detail="questions"]');
    const minuteDetail = dialog.querySelector('[data-detail="minutes"]');
    const passDetail = dialog.querySelector('[data-detail="pass"]');

    startButtons.forEach(button => button.addEventListener('click', () => {
        startForm.action = button.dataset.startAction || startForm.action;
        if (button.dataset.questions) {
            questionDetail.textContent = button.dataset.questions;
            minuteDetail.textContent = button.dataset.minutes + ' min';
            passDetail.textContent = button.dataset.pass;
        }
        stopCamera();
        status.textContent = 'Camera is off. Turn it on to continue.';
        dialog.showModal();
    }));

    enableCameraButton.addEventListener('click', async () => {
        enableCameraButton.disabled = true;
        status.textContent = 'Waiting for camera permission…';
        if (!navigator.mediaDevices?.getUserMedia) {
            status.textContent = 'Camera access is unavailable. Use localhost or a secure HTTPS connection and try a supported browser.';
            enableCameraButton.disabled = false;
            return;
        }
        try {
            cameraStream = await navigator.mediaDevices.getUserMedia({ video: true, audio: false });
            preview.srcObject = cameraStream;
            await preview.play();
            if (preview.videoWidth === 0) {
                await new Promise((resolve, reject) => {
                    const timeout = window.setTimeout(() => reject(new Error('Camera preview did not start.')), 5000);
                    preview.addEventListener('loadeddata', () => {
                        window.clearTimeout(timeout);
                        resolve();
                    }, { once: true });
                });
            }
            const videoTrack = cameraStream.getVideoTracks()[0];
            if (!videoTrack || videoTrack.readyState !== 'live' || preview.videoWidth === 0) {
                throw new Error('No active video track was provided.');
            }
            confirmButton.disabled = false;
            enableCameraButton.hidden = true;
            status.textContent = 'Camera is on. The exam can now be started.';
            videoTrack.addEventListener('ended', () => {
                confirmButton.disabled = true;
                enableCameraButton.hidden = false;
                enableCameraButton.disabled = false;
                status.textContent = 'Camera turned off. Turn it on again before starting.';
                cameraStream = null;
                preview.srcObject = null;
            }, { once: true });
        } catch (error) {
            cameraStream?.getTracks().forEach(track => track.stop());
            cameraStream = null;
            status.textContent = error.name === 'NotAllowedError'
                ? 'Camera permission is required to start the exam. Allow access and try again.'
                : error.name === 'NotFoundError'
                    ? 'No camera was found. Connect a camera to start the exam.'
                    : 'Could not start the camera. Check that it is connected and not in use by another app.';
            enableCameraButton.disabled = false;
        }
    });

    document.getElementById('cancel-start-exam').addEventListener('click', () => dialog.close());
    dialog.addEventListener('close', stopCamera);
    dialog.addEventListener('click', event => {
        if (event.target === dialog) dialog.close();
    });
})();
