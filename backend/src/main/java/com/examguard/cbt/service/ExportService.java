package com.examguard.cbt.service;

import com.examguard.cbt.dto.test.TopicAnalysisDto;
import com.examguard.cbt.model.ExamAttempt;
import com.examguard.cbt.model.ViolationRecord;
import com.examguard.cbt.repository.ExamAttemptRepository;
import com.examguard.cbt.repository.ExamTestRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lowagie.text.*;
import com.lowagie.text.Font;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Service
public class ExportService {

    private final ExamAttemptRepository attemptRepository;
    private final ExamTestRepository testRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ExportService(ExamAttemptRepository attemptRepository,
                         ExamTestRepository testRepository) {
        this.attemptRepository = attemptRepository;
        this.testRepository = testRepository;
    }

    /**
     * Generates a certified PDF Scorecard with Proctoring Audit & Topic Analytics using OpenPDF
     */
    public byte[] generateScorecardPdf(ExamAttempt attempt) throws DocumentException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 36, 36, 36, 36);
        PdfWriter.getInstance(document, out);
        document.open();

        // Fonts
        Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 20, new Color(30, 27, 75));
        Font subtitleFont = FontFactory.getFont(FontFactory.HELVETICA, 11, new Color(100, 116, 139));
        Font sectionHeaderFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 13, new Color(15, 23, 42));
        Font boldFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.BLACK);
        Font regularFont = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.BLACK);
        Font whiteBoldFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.WHITE);

        // Header Banner
        Paragraph title = new Paragraph("EXAMGUARD CBT - EXAMINATION SCORECARD", titleFont);
        title.setAlignment(Element.ALIGN_CENTER);
        document.add(title);

        Paragraph sub = new Paragraph("Official Proctored Assessment Report • Ref: " + attempt.getAttemptCode(), subtitleFont);
        sub.setAlignment(Element.ALIGN_CENTER);
        sub.setSpacingAfter(15);
        document.add(sub);

        // Candidate & Test Details Table
        PdfPTable metaTable = new PdfPTable(2);
        metaTable.setWidthPercentage(100);
        metaTable.setSpacingAfter(12);

        addMetaCell(metaTable, "Candidate Name:", attempt.getStudent().getFullName(), boldFont, regularFont);
        addMetaCell(metaTable, "Username / ID:", attempt.getStudent().getUsername(), boldFont, regularFont);
        addMetaCell(metaTable, "Test Title:", attempt.getTest().getTitle(), boldFont, regularFont);
        addMetaCell(metaTable, "Category:", attempt.getTest().getCategory(), boldFont, regularFont);
        addMetaCell(metaTable, "Submission Date:", attempt.getSubmittedAt() != null
                ? attempt.getSubmittedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd hh:mm a")) : "N/A", boldFont, regularFont);
        long m = attempt.getTimeSpentSeconds() / 60;
        long s = attempt.getTimeSpentSeconds() % 60;
        addMetaCell(metaTable, "Time Taken:", String.format("%02d min %02d sec", m, s), boldFont, regularFont);
        document.add(metaTable);

        // Score Summary Table
        Paragraph scoreTitle = new Paragraph("PERFORMANCE SUMMARY", sectionHeaderFont);
        scoreTitle.setSpacingAfter(6);
        document.add(scoreTitle);

        PdfPTable scoreTable = new PdfPTable(4);
        scoreTable.setWidthPercentage(100);
        scoreTable.setSpacingAfter(15);

        addHeaderCell(scoreTable, "Total Score", whiteBoldFont, new Color(79, 70, 229));
        addHeaderCell(scoreTable, "Max Marks", whiteBoldFont, new Color(79, 70, 229));
        addHeaderCell(scoreTable, "Percentage", whiteBoldFont, new Color(79, 70, 229));
        addHeaderCell(scoreTable, "Accuracy", whiteBoldFont, new Color(79, 70, 229));

        addDataCell(scoreTable, String.valueOf(attempt.getTotalScore()), boldFont);
        addDataCell(scoreTable, String.valueOf(attempt.getMaxMarks()), boldFont);
        addDataCell(scoreTable, attempt.getPercentage() + "%", boldFont);
        addDataCell(scoreTable, attempt.getAccuracy() + "%", boldFont);

        addHeaderCell(scoreTable, "Total Questions", whiteBoldFont, new Color(100, 116, 139));
        addHeaderCell(scoreTable, "Correct", whiteBoldFont, new Color(16, 185, 129));
        addHeaderCell(scoreTable, "Incorrect", whiteBoldFont, new Color(239, 68, 68));
        addHeaderCell(scoreTable, "Unattempted", whiteBoldFont, new Color(148, 163, 184));

        addDataCell(scoreTable, String.valueOf(attempt.getTotalQuestions()), regularFont);
        addDataCell(scoreTable, String.valueOf(attempt.getCorrectCount()), regularFont);
        addDataCell(scoreTable, String.valueOf(attempt.getIncorrectCount()), regularFont);
        addDataCell(scoreTable, String.valueOf(attempt.getUnattemptedCount()), regularFont);

        document.add(scoreTable);

        // Anti-Cheating & Proctoring Report Box
        Paragraph proctorTitle = new Paragraph("ANTI-CHEATING PROCTORING REPORT", sectionHeaderFont);
        proctorTitle.setSpacingAfter(6);
        document.add(proctorTitle);

        PdfPTable proctorTable = new PdfPTable(3);
        proctorTable.setWidthPercentage(100);
        proctorTable.setSpacingAfter(15);

        Color proctorColor = attempt.getTabSwitchCount() == 0 ? new Color(16, 185, 129) : new Color(239, 68, 68);
        addHeaderCell(proctorTable, "Tab Switches Detected", whiteBoldFont, proctorColor);
        addHeaderCell(proctorTable, "Integrity Status", whiteBoldFont, proctorColor);
        addHeaderCell(proctorTable, "Submission Mode", whiteBoldFont, proctorColor);

        addDataCell(proctorTable, String.valueOf(attempt.getTabSwitchCount()), boldFont);
        addDataCell(proctorTable, attempt.getIntegrityStatus(), boldFont);
        addDataCell(proctorTable, attempt.isAutoSubmitted() ? "Auto-Submitted (Violation)" : "Normal Submission", boldFont);
        document.add(proctorTable);

        // Topic-Wise Breakdown
        List<TopicAnalysisDto> topicAnalysisList = new ArrayList<>();
        try {
            if (attempt.getTopicBreakdownJson() != null) {
                topicAnalysisList = objectMapper.readValue(attempt.getTopicBreakdownJson(), new TypeReference<List<TopicAnalysisDto>>() {});
            }
        } catch (Exception e) {}

        if (!topicAnalysisList.isEmpty()) {
            Paragraph topicTitle = new Paragraph("TOPIC-WISE PERFORMANCE BREAKDOWN", sectionHeaderFont);
            topicTitle.setSpacingAfter(6);
            document.add(topicTitle);

            PdfPTable topicTable = new PdfPTable(5);
            topicTable.setWidthPercentage(100);
            topicTable.setSpacingAfter(15);

            addHeaderCell(topicTable, "Topic", whiteBoldFont, new Color(51, 65, 85));
            addHeaderCell(topicTable, "Questions", whiteBoldFont, new Color(51, 65, 85));
            addHeaderCell(topicTable, "Correct", whiteBoldFont, new Color(51, 65, 85));
            addHeaderCell(topicTable, "Score", whiteBoldFont, new Color(51, 65, 85));
            addHeaderCell(topicTable, "Accuracy", whiteBoldFont, new Color(51, 65, 85));

            for (TopicAnalysisDto t : topicAnalysisList) {
                addDataCell(topicTable, t.getTopic(), regularFont);
                addDataCell(topicTable, String.valueOf(t.getTotalQuestions()), regularFont);
                addDataCell(topicTable, String.valueOf(t.getCorrect()), regularFont);
                addDataCell(topicTable, t.getScore() + " / " + t.getMaxScore(), regularFont);
                addDataCell(topicTable, t.getAccuracyPercentage() + "%", regularFont);
            }
            document.add(topicTable);
        }

        // Violation Log (if any)
        List<ViolationRecord> violations = attempt.getViolations();
        if (violations != null && !violations.isEmpty()) {
            Paragraph vTitle = new Paragraph("PROCTORING VIOLATION AUDIT TRAIL", sectionHeaderFont);
            vTitle.setSpacingAfter(6);
            document.add(vTitle);

            PdfPTable vTable = new PdfPTable(4);
            vTable.setWidthPercentage(100);
            vTable.setSpacingAfter(15);

            addHeaderCell(vTable, "#", whiteBoldFont, new Color(185, 28, 28));
            addHeaderCell(vTable, "Type", whiteBoldFont, new Color(185, 28, 28));
            addHeaderCell(vTable, "Timestamp", whiteBoldFont, new Color(185, 28, 28));
            addHeaderCell(vTable, "Action / Event Description", whiteBoldFont, new Color(185, 28, 28));

            for (ViolationRecord vr : violations) {
                addDataCell(vTable, "#" + vr.getViolationNumber(), regularFont);
                addDataCell(vTable, vr.getType(), regularFont);
                addDataCell(vTable, vr.getTimestamp(), regularFont);
                addDataCell(vTable, vr.getDescription(), regularFont);
            }
            document.add(vTable);
        }

        // Footer Note
        Paragraph footer = new Paragraph("Generated automatically by ExamGuard CBT Proctored Platform • Verified by Spring Security & Apache PDFBox", subtitleFont);
        footer.setAlignment(Element.ALIGN_CENTER);
        footer.setSpacingBefore(10);
        document.add(footer);

        document.close();
        return out.toByteArray();
    }

    /**
     * Generates an Excel (.xlsx) spreadsheet of all attempts / leaderboard using Apache POI
     */
    public byte[] generateAttemptsExcel(List<ExamAttempt> attempts, String title) throws IOException {
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            Sheet sheet = workbook.createSheet(title != null ? title : "Exam Results");

            // Header Style
            org.apache.poi.ss.usermodel.Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            headerFont.setFontHeightInPoints((short) 11);

            CellStyle headerStyle = workbook.createCellStyle();
            headerStyle.setFillForegroundColor(IndexedColors.INDIGO.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setFont(headerFont);
            headerStyle.setAlignment(HorizontalAlignment.CENTER);
            headerStyle.setVerticalAlignment(VerticalAlignment.CENTER);

            // Row zebra styles
            CellStyle regularStyle = workbook.createCellStyle();
            regularStyle.setAlignment(HorizontalAlignment.LEFT);

            CellStyle centerStyle = workbook.createCellStyle();
            centerStyle.setAlignment(HorizontalAlignment.CENTER);

            // Columns
            String[] columns = {
                    "Rank / #", "Attempt Code", "Student Name", "Username",
                    "Test Title", "Category", "Score", "Max Marks",
                    "Percentage", "Accuracy %", "Time Taken", "Tab Switches",
                    "Integrity Status", "Auto Submitted?", "Submission Date"
            };

            Row headerRow = sheet.createRow(0);
            headerRow.setHeightInPoints(24);
            for (int i = 0; i < columns.length; i++) {
                org.apache.poi.ss.usermodel.Cell cell = headerRow.createCell(i);
                cell.setCellValue(columns[i]);
                cell.setCellStyle(headerStyle);
            }

            // Fill rows
            int rowIdx = 1;
            for (ExamAttempt a : attempts) {
                Row row = sheet.createRow(rowIdx++);

                row.createCell(0).setCellValue(rowIdx - 1);
                row.createCell(1).setCellValue(a.getAttemptCode());
                row.createCell(2).setCellValue(a.getStudent().getFullName());
                row.createCell(3).setCellValue(a.getStudent().getUsername());
                row.createCell(4).setCellValue(a.getTest().getTitle());
                row.createCell(5).setCellValue(a.getTest().getCategory());
                row.createCell(6).setCellValue(a.getTotalScore());
                row.createCell(7).setCellValue(a.getMaxMarks());
                row.createCell(8).setCellValue(a.getPercentage() + "%");
                row.createCell(9).setCellValue(a.getAccuracy() + "%");

                long m = a.getTimeSpentSeconds() / 60;
                long s = a.getTimeSpentSeconds() % 60;
                row.createCell(10).setCellValue(String.format("%02d:%02d", m, s));
                row.createCell(11).setCellValue(a.getTabSwitchCount());
                row.createCell(12).setCellValue(a.getIntegrityStatus());
                row.createCell(13).setCellValue(a.isAutoSubmitted() ? "YES" : "NO");
                row.createCell(14).setCellValue(a.getSubmittedAt() != null
                        ? a.getSubmittedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")) : "");
            }

            // Auto size columns
            for (int i = 0; i < columns.length; i++) {
                sheet.autoSizeColumn(i);
            }

            workbook.write(out);
            return out.toByteArray();
        }
    }

    private void addMetaCell(PdfPTable table, String label, String value, Font labelFont, Font valueFont) {
        PdfPCell cell = new PdfPCell();
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setPadding(3);
        Paragraph p = new Paragraph();
        p.add(new Chunk(label + " ", labelFont));
        p.add(new Chunk(value != null ? value : "", valueFont));
        cell.addElement(p);
        table.addCell(cell);
    }

    private void addHeaderCell(PdfPTable table, String text, Font font, Color bgColor) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBackgroundColor(bgColor);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setPadding(6);
        table.addCell(cell);
    }

    private void addDataCell(PdfPTable table, String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setPadding(5);
        table.addCell(cell);
    }
}
