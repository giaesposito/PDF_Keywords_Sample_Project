package com.company.pdf

import com.kms.katalon.core.annotation.Keyword
import com.kms.katalon.core.model.FailureHandling
import com.kms.katalon.core.testobject.TestObject
import com.kms.katalon.core.util.KeywordUtil
import com.kms.katalon.core.webui.keyword.WebUiBuiltInKeywords as WebUI
import com.kms.katalon.keyword.pdf.PDF as KatalonPdf
import java.math.BigDecimal
import java.util.regex.Matcher
import java.util.regex.Pattern

/**
 * Generic PDF validation keywords.
 *
 * These keywords are app-agnostic:
 * - Pass the downloaded PDF path returned by PdfDownloadKeywords.waitForPdfDownloadAndRename(...)
 * - Pass either the UI balance text or a TestObject whose text contains the UI balance
 * - Optionally pass a label/pattern to locate the corresponding amount in the PDF
 */
class PdfValidationKeywords {

    /**
     * Verifies that the PDF contains the same monetary amount displayed in the UI text.
     *
     * This is the most reusable method when the PDF text may vary by app. It extracts the first
     * currency/number amount from uiAvailableBalanceText, normalizes it, then checks whether an
     * equivalent normalized amount exists anywhere in the PDF text.
     *
     * @param pdfPath absolute or project-resolved path to the PDF file
     * @param uiAvailableBalanceText text copied from the UI, for example "Available Balance $12,345.67"
     * @return true if the normalized UI amount exists in the PDF
     */
    @Keyword
    boolean verifyPdfContainsUiAvailableBalance(String pdfPath, String uiAvailableBalanceText) {
        String pdfText = getPdfText(pdfPath)
        BigDecimal uiAmount = extractFirstAmount(uiAvailableBalanceText, 'UI available balance text')
        List<BigDecimal> pdfAmounts = extractAllAmounts(pdfText)

        if (pdfAmounts.any { BigDecimal pdfAmount -> pdfAmount.compareTo(uiAmount) == 0 }) {
            KeywordUtil.markPassed("PDF contains available balance from UI: ${uiAmount.toPlainString()}")
            return true
        }

        KeywordUtil.markFailed("PDF does not contain UI available balance. UI amount: ${uiAmount.toPlainString()}. PDF amounts found: ${pdfAmounts*.toPlainString()}")
        return false
    }

    /**
     * Gets the available balance text from a UI TestObject and verifies the same amount exists in the PDF.
     *
     * @param pdfPath absolute or project-resolved path to the PDF file
     * @param uiAvailableBalanceObject TestObject whose visible text contains the UI balance
     * @return true if the normalized UI amount exists in the PDF
     */
    @Keyword
    boolean verifyPdfContainsUiAvailableBalance(String pdfPath, TestObject uiAvailableBalanceObject) {
        String uiAvailableBalanceText = WebUI.getText(uiAvailableBalanceObject)
        return verifyPdfContainsUiAvailableBalance(pdfPath, uiAvailableBalanceText)
    }

    /**
     * Verifies that the amount next to a specific PDF label matches the amount displayed in the UI text.
     *
     * Example labels: "Available Balance", "available balance", "Available balance:"
     * This method searches for the first currency/number amount after that label in the PDF text.
     *
     * @param pdfPath absolute or project-resolved path to the PDF file
     * @param uiAvailableBalanceText text copied from the UI, for example "Available Balance $12,345.67"
     * @param pdfBalanceLabel label before the balance value in the PDF, for example "Available Balance"
     * @return true if the UI amount matches the amount found after the PDF label
     */
    @Keyword
    boolean verifyPdfBalanceLabelMatchesUiText(String pdfPath, String uiAvailableBalanceText, String pdfBalanceLabel) {
        String pdfText = getPdfText(pdfPath)
        BigDecimal uiAmount = extractFirstAmount(uiAvailableBalanceText, 'UI available balance text')
        BigDecimal pdfAmount = extractAmountAfterLabel(pdfText, pdfBalanceLabel)

        if (uiAmount.compareTo(pdfAmount) == 0) {
            KeywordUtil.markPassed("PDF ${pdfBalanceLabel} matches UI amount: ${uiAmount.toPlainString()}")
            return true
        }

        KeywordUtil.markFailed("PDF ${pdfBalanceLabel} does not match UI amount. UI amount: ${uiAmount.toPlainString()}, PDF amount: ${pdfAmount.toPlainString()}")
        return false
    }

    /**
     * Gets the available balance text from a UI TestObject and verifies the PDF label amount matches it.
     *
     * @param pdfPath absolute or project-resolved path to the PDF file
     * @param uiAvailableBalanceObject TestObject whose visible text contains the UI balance
     * @param pdfBalanceLabel label before the balance value in the PDF, for example "Available Balance"
     * @return true if the UI amount matches the amount found after the PDF label
     */
    @Keyword
    boolean verifyPdfBalanceLabelMatchesUiObject(String pdfPath, TestObject uiAvailableBalanceObject, String pdfBalanceLabel) {
        String uiAvailableBalanceText = WebUI.getText(uiAvailableBalanceObject)
        return verifyPdfBalanceLabelMatchesUiText(pdfPath, uiAvailableBalanceText, pdfBalanceLabel)
    }

    /**
     * Verifies the text layout/order of a PDF using a multiline template and ignores values via ellipsis placeholders.
     *
     * This checks structure, not exact values. Each non-empty template line must appear in order.
     * Use three dots (...) anywhere in a line as a wildcard for dynamic values.
     *
     * Example template:
     * '''
     * Credit Card Statement
     * Account Number: ...
     * Period: ...
     * Available Balance: ...
     * Date of Issue: ...
     * '''
     *
     * @param pdfPath absolute path to the PDF file
     * @param layoutTemplate newline-delimited template; use ... to ignore values
     * @return true when all template lines appear in order
     */
    @Keyword
    boolean verifyPdfLayoutMatchesTemplate(String pdfPath, String layoutTemplate) {
        if (!layoutTemplate || layoutTemplate.trim().isEmpty()) {
            throw new IllegalArgumentException('layoutTemplate must not be blank')
        }

        List<String> templateLines = layoutTemplate.readLines().collect { String line -> line.trim() }.findAll { String line -> line }
        return verifyPdfLayoutMatchesTemplate(pdfPath, templateLines)
    }

    /**
     * Verifies the text layout/order of a PDF using template lines and ignores values via ellipsis placeholders.
     *
     * This checks structure, not exact values. Each template line must appear in order.
     * Use three dots (...) anywhere in a line as a wildcard for dynamic values.
     *
     * @param pdfPath absolute path to the PDF file
     * @param templateLines expected lines in order; use ... to ignore values
     * @return true when all template lines appear in order
     */
    @Keyword
    boolean verifyPdfLayoutMatchesTemplate(String pdfPath, List<String> templateLines) {
        if (!templateLines || templateLines.isEmpty()) {
            throw new IllegalArgumentException('templateLines must not be empty')
        }

        String normalizedPdfText = normalizeForLayout(getPdfText(pdfPath))
        int searchStartIndex = 0
        List<String> matchedLines = []

        templateLines.each { String rawLine ->
            String templateLine = rawLine?.trim()

            if (!templateLine) {
                return
            }

            Pattern linePattern = Pattern.compile(templateLineToRegex(templateLine), Pattern.CASE_INSENSITIVE | Pattern.DOTALL)
            Matcher matcher = linePattern.matcher(normalizedPdfText)
            matcher.region(searchStartIndex, normalizedPdfText.length())

            if (!matcher.find()) {
                KeywordUtil.markFailed("PDF layout mismatch. Could not find expected template line in order: '${templateLine}'. Previously matched lines: ${matchedLines}")
                return
            }

            matchedLines.add(templateLine)
            searchStartIndex = matcher.end()
        }

        KeywordUtil.markPassed("PDF layout matched expected template lines in order: ${matchedLines}")
        return true
    }

    /**
     * Convenience keyword for validating the statement layout shown in the current banking scenario.
     * It validates the presence and order of the labels, while ignoring dynamic values.
     *
     * Expected structure:
     * - Credit Card Statement
     * - Account Number: <ignored>
     * - Period: <ignored>
     * - Available Balance: <ignored>
     * - Date of Issue: <ignored>
     *
     * @param pdfPath absolute path to the PDF file
     * @return true when the statement layout is present in order
     */
    @Keyword
    boolean verifyCreditCardStatementLayout(String pdfPath) {
        return verifyPdfLayoutMatchesTemplate(pdfPath, [
            'Credit Card Statement',
            'Account Number: ...',
            'Period: ...',
            'Available Balance: ...',
            'Date of Issue: ...'
        ])
    }

    /**
     * Extracts all readable text from the PDF via the installed Katalon PDF Utility plugin.
     *
     * @param pdfPath absolute or project-resolved path to the PDF file
     * @return full PDF text
     */
    @Keyword
    String getPdfText(String pdfPath) {
        if (!pdfPath || pdfPath.trim().isEmpty()) {
            throw new IllegalArgumentException('pdfPath must not be blank')
        }

        File pdfFile = new File(pdfPath)

        if (!pdfFile.exists() || !pdfFile.isFile()) {
            throw new AssertionError("PDF file does not exist: ${pdfPath}")
        }

        Object extractedText = new KatalonPdf().getAllText(pdfFile.getAbsolutePath())
        String pdfText = extractedText?.toString() ?: ''

        if (pdfText.trim().isEmpty()) {
            throw new AssertionError("No text could be extracted from PDF: ${pdfFile.getAbsolutePath()}")
        }

        return pdfText
    }

    /**
     * Extracts the first monetary amount from any text and returns it as a normalized BigDecimal.
     * Public for debugging or reuse in test scripts.
     *
     * Supported examples:
     * - $12,345.67
     * - USD 12,345.67
     * - 12345.67
     * - (1,234.56) treated as -1234.56
     * - -1,234.56
     */
    @Keyword
    BigDecimal extractFirstAmount(String text, String sourceDescription = 'text') {
        List<BigDecimal> amounts = extractAllAmounts(text)

        if (!amounts) {
            throw new AssertionError("No monetary amount was found in ${sourceDescription}: ${text}")
        }

        return amounts.first()
    }

    private BigDecimal extractAmountAfterLabel(String pdfText, String label) {
        if (!label || label.trim().isEmpty()) {
            throw new IllegalArgumentException('pdfBalanceLabel must not be blank')
        }

        String normalizedPdfText = pdfText.replaceAll(/[\r\n\t]+/, ' ').replaceAll(/\s+/, ' ')
        String quotedLabel = Pattern.quote(label.trim())
        Pattern labelPattern = Pattern.compile(/(?i)${quotedLabel}\s*[:\-]?\s*(.{0,120})/)
        Matcher labelMatcher = labelPattern.matcher(normalizedPdfText)

        if (!labelMatcher.find()) {
            throw new AssertionError("Label '${label}' was not found in the PDF text")
        }

        String textAfterLabel = labelMatcher.group(1)
        return extractFirstAmount(textAfterLabel, "PDF text after label '${label}'")
    }

    private List<BigDecimal> extractAllAmounts(String text) {
        if (!text) {
            return []
        }

        List<BigDecimal> amounts = []
        Pattern amountPattern = Pattern.compile(/(?i)(?:USD\s*)?\$?\s*\(?-?\d{1,3}(?:,\d{3})*(?:\.\d{2})?\)?|(?:USD\s*)?\$?\s*\(?-?\d+(?:\.\d{2})?\)?/)
        Matcher matcher = amountPattern.matcher(text)

        while (matcher.find()) {
            String rawAmount = matcher.group()
            BigDecimal parsedAmount = parseAmount(rawAmount)

            if (parsedAmount != null) {
                amounts.add(parsedAmount)
            }
        }

        return amounts
    }

    private BigDecimal parseAmount(String rawAmount) {
        if (!rawAmount) {
            return null
        }

        String cleaned = rawAmount.trim()
        boolean negativeByParentheses = cleaned.startsWith('(') && cleaned.endsWith(')')

        cleaned = cleaned.replaceAll(/(?i)USD/, '')
        cleaned = cleaned.replace('$', '')
        cleaned = cleaned.replace(',', '')
        cleaned = cleaned.replace('(', '')
        cleaned = cleaned.replace(')', '')
        cleaned = cleaned.replaceAll(/\s+/, '')

        if (!cleaned || cleaned == '-' || cleaned == '.') {
            return null
        }

        BigDecimal amount = new BigDecimal(cleaned)

        if (negativeByParentheses && amount.compareTo(BigDecimal.ZERO) > 0) {
            amount = amount.negate()
        }

        return amount.setScale(2, BigDecimal.ROUND_HALF_UP)
    }

    private String normalizeForLayout(String text) {
        return (text ?: '').replaceAll(/[\r\n\t]+/, ' ').replaceAll(/\s+/, ' ').trim()
    }

    private String templateLineToRegex(String templateLine) {
        List<String> parts = templateLine.split(/\.\.\./, -1) as List<String>
        StringBuilder regex = new StringBuilder()

        parts.eachWithIndex { String part, int index ->
            if (index > 0) {
                regex.append('.*?')
            }

            if (part) {
                regex.append(quoteLiteralWithFlexibleWhitespace(part))
            }
        }

        return regex.toString()
    }

    private String quoteLiteralWithFlexibleWhitespace(String text) {
        List<String> tokens = text.split(/\s+/, -1) as List<String>
        return tokens.collect { String token -> Pattern.quote(token) }.join('\\s+')
    }
}
