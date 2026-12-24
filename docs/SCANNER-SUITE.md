# In-app scanner suite

The scanner opens from Scan. It uses CameraX for camera capture and the Android picker to import photos. Review lets users add and remove pages, rotate or crop a scan, adjust the image and draw a signature. Back from review returns to capture while keeping the pages. Leaving a session with captured pages asks for confirmation.

Camera use is scoped to capture. Scan review and export decode bounded images, apply the saved photo orientation and fit each page into a PDF page. Session files are stored privately and cleared when the flow finishes or is dismissed. Save a copy or share from the result screen.

Scan exports contain page images. OCR mode extracts Hindi or English text on-device into editable content. Camera permission is requested for capture, and the photo and document pickers grant access to the selected inputs.

## Phone checks

- Scan with the available front and back cameras in both orientations. Check the direction of text in review and export.
- Leave camera mode and check that Android clears its camera indicator.
- Add pages from camera and picker, back out to capture, then export. Check page order, crop and signature strokes.
- Try an image-only Hindi scan in Scan mode and OCR mode, and confirm the PDF and extracted text match the selected workflow.
