# Mushtariyati Android design
Google Stitch project (created and visually verified): https://stitch.google.com/projects/5126119421336051990
Seven RTL screens: Home, aisle shopping, product catalogue, handwritten list capture, OCR review, receipt audit, and trip history, with coordinated light/dark themes.
Implementation: native Jetpack Compose with IBM Plex Sans Arabic (OFL in this directory), deep teal #004541/#115E59, amber #FE932C, light background #F6FAF6 and dark #101412. The Stitch design uses 16dp margins and rounded cards.
Offline PaddleOCR model assets remain pinned and hash-verified. Handwriting and receipt recognition are fallible; every uncertain OCR line and every receipt line requires review. Prices in Jordanian dinars are stored as integer fils. No user documents or account keys are committed.
