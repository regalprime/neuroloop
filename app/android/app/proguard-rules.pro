# pdfbox-android references the optional JPEG2000 decoder, which isn't bundled.
# Only needed for JPX images inside PDFs; safe to ignore otherwise.
-dontwarn com.gemalto.jp2.JP2Decoder
