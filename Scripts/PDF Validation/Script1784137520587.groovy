import static com.kms.katalon.core.checkpoint.CheckpointFactory.findCheckpoint
import static com.kms.katalon.core.testcase.TestCaseFactory.findTestCase
import static com.kms.katalon.core.testdata.TestDataFactory.findTestData
import static com.kms.katalon.core.testobject.ObjectRepository.findTestObject
import static com.kms.katalon.core.testobject.ObjectRepository.findWindowsObject
import com.kms.katalon.core.checkpoint.Checkpoint as Checkpoint
import com.kms.katalon.core.cucumber.keyword.CucumberBuiltinKeywords as CucumberKW
import com.kms.katalon.core.mobile.keyword.MobileBuiltInKeywords as Mobile
import com.kms.katalon.core.model.FailureHandling as FailureHandling
import com.kms.katalon.core.testcase.TestCase as TestCase
import com.kms.katalon.core.testdata.TestDataFactory as TestDataFactory
import com.kms.katalon.core.testdata.TestData as TestData
import com.kms.katalon.core.testng.keyword.TestNGBuiltinKeywords as TestNGKW
import com.kms.katalon.core.testobject.TestObject as TestObject
import com.kms.katalon.core.webservice.keyword.WSBuiltInKeywords as WS
import com.kms.katalon.core.webui.keyword.WebUiBuiltInKeywords as WebUI
import com.kms.katalon.core.windows.keyword.WindowsBuiltinKeywords as Windows
import internal.GlobalVariable as GlobalVariable
import org.openqa.selenium.Keys as Keys

String downloadFolder = 'Downloads/PDF Validation'
String pdfNamePrefix = 'Katalian_Document'

// Configure the browser download folder BEFORE opening the browser.
CustomKeywords.'com.company.download.PdfDownloadKeywords.configurePdfDownload'(downloadFolder)

try {
    WebUI.openBrowser('')

    WebUI.navigateToUrl('https://katalian-banking-qa.vercel.app/login')

    WebUI.setText(findTestObject('Object Repository/Page_Katalian Bank  Private Wealth Management/input_Secure ID_qa_username'), 
        'bankinguser123')

    WebUI.setEncryptedText(findTestObject('Object Repository/Page_Katalian Bank  Private Wealth Management/input_Access Code_qa_password'), 
        'CS9RmWxFPRFoMJc95WUBEN4WG8mxfTJo')

    WebUI.click(findTestObject('Object Repository/Page_Katalian Bank  Private Wealth Management/button_Enter Vault Access'))

    // Capture the UI available balance text before downloading the PDF.
    // Replace this locator with the Object Repository item that contains the available balance in your UI.
    String uiAvailableBalanceText = WebUI.getText(findTestObject('Object Repository/Page_Katalian Bank  Private Wealth Management/text_Available Balance'))

    WebUI.click(findTestObject('Object Repository/Page_Katalian Bank  Private Wealth Management/button_Document Library'))

    WebUI.click(findTestObject('Object Repository/Page_Katalian Bank  Private Wealth Management/button_Download Loan Request Form (PDF)'))

    String downloadedPdfPath = CustomKeywords.'com.company.download.PdfDownloadKeywords.waitForPdfDownloadAndRename'(pdfNamePrefix, downloadFolder, 60)

    WebUI.comment("Final PDF path: ${downloadedPdfPath}")

    CustomKeywords.'com.company.pdf.PdfValidationKeywords.verifyPdfBalanceLabelMatchesUiText'(downloadedPdfPath, uiAvailableBalanceText, 'Available Balance')
} finally {
    WebUI.closeBrowser(FailureHandling.OPTIONAL)
}
