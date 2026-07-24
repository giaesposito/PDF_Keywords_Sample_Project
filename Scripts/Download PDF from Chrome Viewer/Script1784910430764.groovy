import static com.kms.katalon.core.testobject.ObjectRepository.findTestObject

import com.company.download.PdfDownloadKeywords
import com.kms.katalon.core.webui.keyword.WebUiBuiltInKeywords as WebUI

// ---------------------------------------------------------------------------
// Sample: Download a PDF that opens directly in Chrome's native PDF viewer.
//
// Use this pattern when the app navigates the browser to a URL that serves
// a PDF (e.g. displayBinaryData?...) rather than triggering a file download
// via a button click.
//
// No configurePdfDownload() call needed — the keyword reuses the active
// browser session and its cookies to fetch the file via HTTP.
// ---------------------------------------------------------------------------

PdfDownloadKeywords pdfHelper = new PdfDownloadKeywords()

// 1. Open the browser and navigate to the application
WebUI.openBrowser('')

	WebUI.navigateToUrl('https://katalian-banking-qa.vercel.app/login')

	WebUI.setText(findTestObject('Object Repository/Page_Katalian Bank  Private Wealth Management/input_Secure ID_qa_username'),
		'bankinguser123')

	WebUI.setEncryptedText(findTestObject('Object Repository/Page_Katalian Bank  Private Wealth Management/input_Access Code_qa_password'),
		'CS9RmWxFPRFoMJc95WUBEN4WG8mxfTJo')

	WebUI.click(findTestObject('Object Repository/Page_Katalian Bank  Private Wealth Management/button_Enter Vault Access'))

	WebUI.click(findTestObject('Object Repository/Page_Katalian Bank  Private Wealth Management/button_Document Library'))


WebUI.waitForPageLoad(15)

// 4. Download the PDF that is currently displayed in the Chrome PDF viewer.
//    The keyword grabs the current URL + session cookies and fetches the file
//    directly — bypassing the Chrome viewer UI entirely.
//
//    Overloads available:
//      pdfHelper.downloadCurrentPdfPage('prefix')
//      pdfHelper.downloadCurrentPdfPage('prefix', 'Downloads/CustomFolder')
//      pdfHelper.downloadCurrentPdfPage('prefix', 'Downloads/CustomFolder', 90)
String savedPath = pdfHelper.downloadCurrentPdfPage('PolicyDocument')

// 5. Verify the file was saved
File savedFile = new File(savedPath)
WebUI.comment("PDF saved: ${savedPath}")
assert savedFile.exists() : "Expected PDF file was not found at: ${savedPath}"
assert savedFile.length() > 0 : "Downloaded PDF is empty: ${savedPath}"

WebUI.comment("Download verified — file size: ${savedFile.length()} bytes")

