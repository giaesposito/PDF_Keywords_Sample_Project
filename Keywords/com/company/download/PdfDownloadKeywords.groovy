package com.company.download

import com.kms.katalon.core.annotation.Keyword
import com.kms.katalon.core.configuration.RunConfiguration
import com.kms.katalon.core.webui.keyword.WebUiBuiltInKeywords as WebUI
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import java.text.SimpleDateFormat

/**
 * Generic PDF download helper keywords.
 *
 * Usage pattern in any WebUI test:
 * 1. Call configurePdfDownload(...) BEFORE WebUI.openBrowser('').
 * 2. Perform the app-specific action that downloads a PDF.
 * 3. Call waitForPdfDownloadAndRename(...) AFTER the download click.
 *
 * The keywords use OS-independent java.nio.file.Path handling, so they work on
 * Windows, macOS, and Linux as long as the browser honors the configured download directory.
 */
class PdfDownloadKeywords {

    private static final String TEMP_FOLDER_NAME = 'browser-temp'
    private static final String DEFAULT_RELATIVE_DOWNLOAD_FOLDER = 'Downloads/PDF Downloads'
    private static final int DEFAULT_TIMEOUT_SECONDS = 60

    /**
     * Configure Chrome/Chromium download preferences for PDFs using the default project folder:
     * <projectDir>/Downloads/PDF Downloads.
     *
     * Call this before WebUI.openBrowser('').
     *
     * @return absolute path of the temporary browser download folder
     */
    @Keyword
    String configurePdfDownload() {
        return configurePdfDownload(DEFAULT_RELATIVE_DOWNLOAD_FOLDER)
    }

    /**
     * Configure Chrome/Chromium download preferences for PDFs.
     *
     * Call this before WebUI.openBrowser('').
     *
     * @param relativeDownloadFolder project-relative or absolute folder where final PDFs should be stored
     * @return absolute path of the temporary browser download folder
     */
    @Keyword
    String configurePdfDownload(String relativeDownloadFolder) {
        Path downloadPath = resolveDownloadPath(relativeDownloadFolder)
        Path browserDownloadPath = downloadPath.resolve(TEMP_FOLDER_NAME)

        Files.createDirectories(downloadPath)
        Files.createDirectories(browserDownloadPath)
        cleanFolder(browserDownloadPath.toFile())

        Map<String, Object> chromePrefs = [
            'download.default_directory'        : browserDownloadPath.toAbsolutePath().normalize().toString(),
            'download.prompt_for_download'      : false,
            'download.directory_upgrade'        : true,
            'plugins.always_open_pdf_externally': true,
            'safebrowsing.enabled'              : true
        ]

        // Chrome download settings must be passed as a single preferences map.
        // Passing download.default_directory, download.prompt_for_download, etc. as separate
        // top-level capabilities causes ChromeDriver to reject the session as non-W3C compliant.
        RunConfiguration.setWebDriverPreferencesProperty('prefs', chromePrefs)

        return browserDownloadPath.toAbsolutePath().normalize().toString()
    }

    /**
     * Wait for a PDF downloaded into the default project folder, then rename it with a timestamp.
     * Final filename format: <fileNamePrefix>_yyyyMMdd_HHmmss.pdf
     *
     * @param fileNamePrefix filename prefix to use before the timestamp
     * @return absolute path of the final renamed PDF
     */
    @Keyword
    String waitForPdfDownloadAndRename(String fileNamePrefix) {
        return waitForPdfDownloadAndRename(fileNamePrefix, DEFAULT_RELATIVE_DOWNLOAD_FOLDER, DEFAULT_TIMEOUT_SECONDS)
    }

    /**
     * Wait for a PDF downloaded into the selected folder, then rename it with a timestamp.
     * Final filename format: <fileNamePrefix>_yyyyMMdd_HHmmss.pdf
     *
     * @param fileNamePrefix filename prefix to use before the timestamp
     * @param relativeDownloadFolder project-relative or absolute folder where final PDFs should be stored
     * @return absolute path of the final renamed PDF
     */
    @Keyword
    String waitForPdfDownloadAndRename(String fileNamePrefix, String relativeDownloadFolder) {
        return waitForPdfDownloadAndRename(fileNamePrefix, relativeDownloadFolder, DEFAULT_TIMEOUT_SECONDS)
    }

    /**
     * Wait for a PDF downloaded into the selected folder, then rename it with a timestamp.
     * Final filename format: <fileNamePrefix>_yyyyMMdd_HHmmss.pdf
     *
     * @param fileNamePrefix filename prefix to use before the timestamp
     * @param relativeDownloadFolder project-relative or absolute folder where final PDFs should be stored
     * @param timeoutInSeconds maximum time to wait for PDF download completion
     * @return absolute path of the final renamed PDF
     */
    @Keyword
    String waitForPdfDownloadAndRename(String fileNamePrefix, String relativeDownloadFolder, int timeoutInSeconds) {
        Path downloadPath = resolveDownloadPath(relativeDownloadFolder)
        Path browserDownloadPath = downloadPath.resolve(TEMP_FOLDER_NAME)

        Files.createDirectories(downloadPath)
        Files.createDirectories(browserDownloadPath)

        File downloadedPdf = waitForDownloadedPdf(browserDownloadPath.toFile(), timeoutInSeconds)
        String safePrefix = sanitizeFileNamePrefix(fileNamePrefix)
        String timestamp = new SimpleDateFormat('yyyyMMdd_HHmmss').format(new Date())
        String finalFileName = "${safePrefix}_${timestamp}.pdf"
        Path finalPdfPath = downloadPath.resolve(finalFileName)

        Files.move(downloadedPdf.toPath(), finalPdfPath, StandardCopyOption.REPLACE_EXISTING)

        String absoluteFinalPath = finalPdfPath.toAbsolutePath().normalize().toString()
        WebUI.comment("PDF downloaded to: ${absoluteFinalPath}")

        return absoluteFinalPath
    }

    private Path resolveDownloadPath(String downloadFolder) {
        if (!downloadFolder || downloadFolder.trim().isEmpty()) {
            downloadFolder = DEFAULT_RELATIVE_DOWNLOAD_FOLDER
        }

        Path suppliedPath = Paths.get(downloadFolder.trim())

        if (suppliedPath.isAbsolute()) {
            return suppliedPath.toAbsolutePath().normalize()
        }

        return Paths.get(RunConfiguration.getProjectDir()).resolve(suppliedPath).toAbsolutePath().normalize()
    }

    private void cleanFolder(File folder) {
        folder.listFiles()?.each { File file ->
            if (file.isFile()) {
                file.delete()
            }
        }
    }

    private File waitForDownloadedPdf(File folder, int timeoutInSeconds) {
        long endTime = System.currentTimeMillis() + (timeoutInSeconds * 1000L)

        while (System.currentTimeMillis() < endTime) {
            File[] partialDownloadFiles = folder.listFiles({ File dir, String name ->
                String lowerName = name.toLowerCase()
                lowerName.endsWith('.crdownload') || lowerName.endsWith('.part') || lowerName.endsWith('.tmp')
            } as FilenameFilter)

            File[] pdfFiles = folder.listFiles({ File dir, String name ->
                name.toLowerCase().endsWith('.pdf')
            } as FilenameFilter)

            if (pdfFiles && pdfFiles.length > 0 && (!partialDownloadFiles || partialDownloadFiles.length == 0)) {
                File newestPdf = pdfFiles.sort { -it.lastModified() }.first()

                if (isFileDownloadComplete(newestPdf)) {
                    return newestPdf
                }
            }

            WebUI.delay(1)
        }

        throw new AssertionError("No completed PDF file was downloaded to ${folder.getAbsolutePath()} within ${timeoutInSeconds} seconds")
    }

    private boolean isFileDownloadComplete(File file) {
        if (!file.exists() || !file.isFile() || file.length() == 0) {
            return false
        }

        long firstSize = file.length()
        WebUI.delay(1)
        long secondSize = file.length()

        return firstSize == secondSize
    }

    private String sanitizeFileNamePrefix(String fileNamePrefix) {
        String prefix = fileNamePrefix ?: 'PDF_Document'
        prefix = prefix.trim()

        if (prefix.isEmpty()) {
            prefix = 'PDF_Document'
        }

        // Remove characters that are invalid in Windows filenames and unsafe on macOS/Linux.
        prefix = prefix.replaceAll(/[\\\/:*?"<>|]/, '_')
        prefix = prefix.replaceAll(/\s+/, '_')

        return prefix
    }
}
