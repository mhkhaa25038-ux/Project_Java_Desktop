package com.labsync.report;

import com.labsync.common.StatusPalette;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.AtomicMoveNotSupportedException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Objects;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/**
 * Generates a genuine, formatted .xlsx report from exactly the rows visible in
 * the JavaFX report table. Text is always written as text, never as a formula.
 * Does not execute database queries, so it cannot bypass the report role checks.
 */
public final class ExcelReportExporter {
  private ExcelReportExporter() {}

  private static final int HEADER_ROW = 3;
  private static final int FIRST_DATA_ROW = HEADER_ROW + 1;
  private static final int MAX_ROWS = 25_000; // XSSFWorkbook is in-memory; protect desktop from OOM.
  private static final int MAX_TEXT = 32_000; // Below Excel's 32,767 character cell limit.
  private static final String FONT_NAME = "Arial";
  private static final DateTimeFormatter GENERATED_AT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.US);

  public static void write(Path path, String reportName, List<String> columns,
                           List<Map<String,Object>> visibleRows, String filterDescription) throws IOException {
    write(path,reportName,columns,visibleRows,filterDescription,List.of(),"");
  }

  /** Adds a human-readable summary sheet; all statistics reflect exported rows only. */
  public static void write(Path path, String reportName, List<String> columns,
                           List<Map<String,Object>> visibleRows, String filterDescription,
                           List<ReportInsights.Metric> metrics, String explanation) throws IOException {
    Objects.requireNonNull(path, "File destination");
    Objects.requireNonNull(columns, "Report columns");
    Objects.requireNonNull(visibleRows, "Report rows");
    if (columns.isEmpty()) throw new IllegalArgumentException("The report has no columns to export.");
    if (columns.size() > 160) throw new IllegalArgumentException("The report contains too many columns to display.");
    if (visibleRows.size() > MAX_ROWS) throw new IllegalArgumentException(
        "Report exceeds " + MAX_ROWS + " rows. Filter by date before exporting to Excel.");
    String filename = path.getFileName() == null ? "" : path.getFileName().toString().toLowerCase(Locale.ROOT);
    if (!filename.endsWith(".xlsx")) throw new IllegalArgumentException("Choose a filename ending with .xlsx");

    try (XSSFWorkbook wb = new XSSFWorkbook()) {
      Styles st = new Styles(wb);
      buildOverview(wb,st,reportName,visibleRows.size(),filterDescription,metrics,explanation);
      Sheet sheet = wb.createSheet("Details");
      int last = columns.size()-1;
      sheet.setDisplayGridlines(false);
      sheet.setFitToPage(true);
      sheet.setHorizontallyCenter(true);
      sheet.setRepeatingRows(new CellRangeAddress(HEADER_ROW, HEADER_ROW, 0, last));
      sheet.createFreezePane(0, FIRST_DATA_ROW);
      PrintSetup print = sheet.getPrintSetup();
      print.setPaperSize(PrintSetup.A4_PAPERSIZE);
      print.setLandscape(true);
      print.setFitWidth((short)1);
      print.setFitHeight((short)0); // Additional vertical pages are okay.
      sheet.setMargin(Sheet.LeftMargin, 0.25);
      sheet.setMargin(Sheet.RightMargin, 0.25);
      sheet.setMargin(Sheet.TopMargin, 0.4);
      sheet.setMargin(Sheet.BottomMargin, 0.4);
      sheet.getFooter().setLeft("LabSync - Computer Lab Management System");
      sheet.getFooter().setRight("Page &P of &N");

      Row titleRow = sheet.createRow(0); titleRow.setHeightInPoints(31);
      paintMerged(titleRow, last, displayTitle(reportName), st.title, sheet);
      Row metaRow = sheet.createRow(1); metaRow.setHeightInPoints(22);
      paintMerged(metaRow, last, "LabSync  |  Exported " + LocalDateTime.now().format(GENERATED_AT)
          + "  |  " + visibleRows.size() + " records", st.metadata, sheet);
      Row filterRow = sheet.createRow(2); filterRow.setHeightInPoints(25);
      paintMerged(filterRow, last, "Filters: " + ((filterDescription == null || filterDescription.isBlank())
          ? "None" : clean(filterDescription)), st.filter, sheet);

      Row headings = sheet.createRow(HEADER_ROW);headings.setHeightInPoints(28);
      int[] widths = new int[columns.size()];
      for (int j=0; j<columns.size(); j++) {
        String header = friendlyHeader(columns.get(j));
        Cell cell = headings.createCell(j, CellType.STRING);
        cell.setCellValue(header);cell.setCellStyle(st.heading);
        widths[j] = Math.min(38, Math.max(12, header.length() + 2));
      }

      for (int i=0; i<visibleRows.size(); i++) {
        Row row = sheet.createRow(FIRST_DATA_ROW+i);
        row.setHeightInPoints(22);
        Map<String,Object> values = visibleRows.get(i);
        int maxWrappedLines = 1;
        for (int j=0; j<columns.size(); j++) {
          String key = columns.get(j);
          Object value = values.get(key);
          Cell cell = row.createCell(j);
          boolean odd = (i & 1) == 1;
          String raw = value == null ? "" : clean(reportValue(key,value.toString()));
          int measured = Math.min(38, Math.max(12, raw.length()+2));
          if (i < 300) widths[j] = Math.max(widths[j], measured);

          if (isStatusField(key)) {
            // Status colors use the same semantics as the JavaFX table badges.
            // In particular, an OPEN incident is pending, while an OPEN class is active.
            cell.setCellValue(raw);
            cell.setCellStyle(st.statusStyle(StatusPalette.cssClass(reportName,key,raw)));
          } else if (isIdentifier(key)) {
            // Keep IDs, national IDs, phone numbers and codes as text so Excel
            // does not strip leading zeros or lose precision after 15 digits.
            cell.setCellValue(raw);
            cell.setCellStyle(odd ? st.textOdd : st.textEven);
          } else if (value instanceof java.sql.Date sqlDate) {
            cell.setCellValue(sqlDate);
            cell.setCellStyle(odd ? st.dateOdd : st.dateEven);
          } else if (value instanceof Timestamp timestamp) {
            cell.setCellValue(timestamp);
            cell.setCellStyle(odd ? st.dateTimeOdd : st.dateTimeEven);
          } else if (value instanceof LocalDate localDate) {
            cell.setCellValue(localDate);
            cell.setCellStyle(odd ? st.dateOdd : st.dateEven);
          } else if (value instanceof LocalDateTime localDateTime) {
            cell.setCellValue(localDateTime);
            cell.setCellStyle(odd ? st.dateTimeOdd : st.dateTimeEven);
          } else if (value instanceof Instant instant) {
            cell.setCellValue(Date.from(instant));
            cell.setCellStyle(odd ? st.dateTimeOdd : st.dateTimeEven);
          } else if (value instanceof Date date) {
            cell.setCellValue(date);
            cell.setCellStyle(odd ? st.dateTimeOdd : st.dateTimeEven);
          } else if (value instanceof Number number && !(value instanceof BigDecimal bd && bd.scale() > 12)) {
            cell.setCellValue(number.doubleValue());
            cell.setCellStyle(odd ? st.numericOdd : st.numericEven);
          } else {
            // A literal string beginning with '=' remains CellType.STRING,
            // never formula. Text is also sanitized for invalid XML controls.
            cell.setCellValue(raw);
            cell.setCellStyle(odd ? st.textOdd : st.textEven);
            int lineCount = Math.max(1, (raw.length() + Math.max(10,widths[j])-6)
                / Math.max(10,widths[j]-5));
            lineCount += (int)raw.chars().filter(c -> c == '\n').count();
            maxWrappedLines = Math.max(maxWrappedLines, Math.min(11, lineCount));
          }
        }
        row.setHeightInPoints(Math.min(190, Math.max(22, maxWrappedLines * 15 + 6)));
      }

      for (int j=0;j<columns.size();j++) {
        String colName=columns.get(j).toLowerCase(Locale.ROOT);
        int adjusted=widths[j];
        if (colName.contains("description") || colName.contains("summary")
            || colName.contains("note") || colName.contains("reason")
            || colName.contains("title")) adjusted=Math.max(adjusted, 32);
        if (colName.contains("date") || colName.contains("_at")) adjusted=Math.max(adjusted, 22);
        sheet.setColumnWidth(j, Math.min(38,Math.max(12,adjusted))*256);
      }
      sheet.setAutoFilter(new CellRangeAddress(HEADER_ROW,
          Math.max(HEADER_ROW, FIRST_DATA_ROW + visibleRows.size() - 1), 0, last));
      if (visibleRows.isEmpty()) {
        Row empty=sheet.createRow(FIRST_DATA_ROW);empty.setHeightInPoints(28);
        paintMerged(empty,last,"No records match the current filters.",st.empty,sheet);
      }
      // Write to a temporary sibling first. The existing file is only replaced
      // once the complete workbook has been generated successfully.
      Path absolute = path.toAbsolutePath();
      Path temp = Files.createTempFile(absolute.getParent(), "labsync-export-", ".xlsx.tmp");
      try {
        try (OutputStream out = Files.newOutputStream(temp)) { wb.write(out); }
        try {
          Files.move(temp, absolute, StandardCopyOption.REPLACE_EXISTING,
              StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException unsupported) {
          Files.move(temp, absolute, StandardCopyOption.REPLACE_EXISTING);
        }
      } finally {
        Files.deleteIfExists(temp);
      }
    }
  }

  /** A compact, printable summary: no oversized banner blocks or empty decorative sections. */
  private static void buildOverview(XSSFWorkbook wb,Styles st,String reportName,int count,
                                    String filterDescription,List<ReportInsights.Metric> metrics,String explanation){
    Sheet overview=wb.createSheet("Summary");
    overview.setDisplayGridlines(false);
    overview.setColumnWidth(0,33*256);overview.setColumnWidth(1,20*256);
    overview.setColumnWidth(2,22*256);overview.setColumnWidth(3,22*256);
    Row title=overview.createRow(0);title.setHeightInPoints(32);
    paintMerged(title,3,displayTitle(reportName),st.title,overview);
    Row moment=overview.createRow(1);moment.setHeightInPoints(22);
    paintMerged(moment,3,"LabSync  |  " + LocalDateTime.now().format(GENERATED_AT)
         + "  |  " + count + " records",st.metadata,overview);
    Row heading=overview.createRow(3);heading.setHeightInPoints(22);
    paintMerged(heading,3,"KEY FIGURES",st.subtitle,overview);
    int cursor=4;
    if(metrics!=null)for(ReportInsights.Metric metric:metrics){
      Row metricRow=overview.createRow(cursor++);metricRow.setHeightInPoints(22);
      Cell key=metricRow.createCell(0);key.setCellValue(clean(metric.label()));key.setCellStyle(st.textEven);
      Cell value=metricRow.createCell(1);
      String metricValue=metric.value()==null?"":metric.value().replace(",","").trim();
      if(metricValue.matches("[0-9]+")){
        try {value.setCellValue(Long.parseLong(metricValue));value.setCellStyle(st.metricNumber);}
        catch(NumberFormatException e){value.setCellValue(clean(metric.value()));value.setCellStyle(st.textOdd);}
      } else {value.setCellValue(clean(metric.value()));value.setCellStyle(st.textOdd);}
    }
    cursor++;
    Row filterHeading=overview.createRow(cursor++);filterHeading.setHeightInPoints(22);
    paintMerged(filterHeading,3,"FILTERS",st.subtitle,overview);
    Row filter=overview.createRow(cursor++);filter.setHeightInPoints(30);
    paintMerged(filter,3,clean(filterDescription==null||filterDescription.isBlank()
        ?"None":filterDescription),st.filter,overview);
    if(explanation!=null && !explanation.isBlank()){
      cursor++;
      Row scopeHeading=overview.createRow(cursor++);scopeHeading.setHeightInPoints(22);
      paintMerged(scopeHeading,3,"REPORT NOTES",st.subtitle,overview);
      Row scopeNote=overview.createRow(cursor);scopeNote.setHeightInPoints(45);
      paintMerged(scopeNote,3,clean(explanation),st.filter,overview);
    }
    overview.createFreezePane(0,2);
    overview.setFitToPage(true);
    PrintSetup setup=overview.getPrintSetup();
    setup.setPaperSize(PrintSetup.A4_PAPERSIZE);setup.setLandscape(true);
    setup.setFitWidth((short)1);setup.setFitHeight((short)1);
    overview.getFooter().setLeft("LabSync | Management Reports");
    overview.getFooter().setRight("Page &P of &N");
  }

  private static String displayTitle(String title) {
    return switch(title == null ? "" : title) {
      case "Report: Enrollment" -> "CLASS ENROLLMENT REPORT";
      case "Report: Lab Equipment" -> "COMPUTER LAB EQUIPMENT REPORT";
      case "Report: Session Usage" -> "PRACTICAL SESSION REPORT";
      case "Report: Incidents" -> "EQUIPMENT INCIDENT REPORT";
      case "Report: Attendance" -> "STUDENT ATTENDANCE REPORT";
      case "Report: Room Usage History" -> "ROOM ASSIGNMENT HISTORY";
      default -> clean(title == null ? "REPORT" : title);
    };
  }
  private static String clean(String text) {
    if (text == null) return "";
    StringBuilder b = new StringBuilder(Math.min(text.length(),MAX_TEXT));
    for (int i=0;i<text.length()&&b.length()<MAX_TEXT;i++) {
      char c = text.charAt(i);
      if (c=='\r') { b.append('\n');if (i+1<text.length()&&text.charAt(i+1)=='\n')i++; }
      else if (c=='\n'||c=='\t'||c>=0x20) b.append(c);
      else b.append(' ');
    }
    return b.toString();
  }
  /** Human-readable English captions; SQL column identifiers remain unchanged. */
  private static String friendlyHeader(String key) {
    String k = key == null ? "" : key.toLowerCase(Locale.ROOT);
    return clean(switch (k) {
      case "batch_id" -> "Class ID";
      case "batch_code" -> "Class Code";
      case "track_type" -> "Class Type";
      case "max_students" -> "Maximum Enrollment";
      case "start_date" -> "Start Date";
      case "end_date" -> "End Date";
      case "title" -> "Incident Title";
      case "description" -> "Description";
      case "note" -> "Notes";
      case "updated_at" -> "Last Updated";
      case "student_code" -> "Student Code";
      case "active_students" -> "Current Enrollments";
      case "remaining_seats" -> "Remaining Seats";
      case "lab_id" -> "Lab ID";
      case "lab_code" -> "Lab Code";
      case "lab_name" -> "Lab Name";
      case "capacity" -> "Capacity";
      case "total_computers" -> "Total Computers";
      case "working_computers" -> "Working Computers";
      case "faulty_computers" -> "Faulty Computers";
      case "maintenance_computers" -> "Computers Under Maintenance";
      case "session_id" -> "Session ID";
      case "start_at" -> "Start";
      case "end_at" -> "End";
      case "session_status" -> "Session Status";
      case "instructor_name" -> "Instructor Name";
      case "computer_code" -> "Computer Code";
      case "computer_status" -> "Computer Status";
      case "incident_code" -> "Incident Code";
      case "severity" -> "Severity";
      case "status" -> "Status";
      case "reported_at" -> "Reported At";
      case "resolved_at" -> "Resolved At";
      case "closed_at" -> "Closed At";
      case "assigned_technician" -> "Technical Staff";
      case "technician_name" -> "Assigned Technician";
      case "cancelled_enrollments" -> "Cancelled Enrollments";
      case "student_name" -> "Student Full Name";
      case "technology_name" -> "Training Technology";
      case "recorded_at" -> "Attendance Recorded At";
      case "attendance_status" -> "Attendance Status";
      case "allocation_status" -> "Room Assignment Status";
      case "allocation_id" -> "Room Assignment ID";
      case "allocated_at" -> "Assigned At";
      case "released_at" -> "Room Assignment Cancelled At";
      default -> key == null ? "" : key.replace('_', ' ');
    });
  }
  /** Present status codes consistently in English without modifying stored SQL values. */
  private static String reportValue(String key,String raw){
    if(raw==null)return "";
    if(!List.of("status","session_status","allocation_status","attendance_status",
        "severity","track_type","computer_status").contains(key))return raw;
    return switch(raw){
      case "IN_PROGRESS" -> "In Progress";
      case "UNDER_MAINTENANCE" -> "Under Maintenance";
      case "FAST_TRACK" -> "Fast Track";
      case "NORMAL_TRACK" -> "Normal Track";
      case "SLOW_TRACK" -> "Slow Track";
      case "RELEASED" -> "Assignment Cancelled";
      case "RESOLVED" -> "Resolved";
      case "CANCELLED" -> "Cancelled";
      case "WORKING" -> "Working";
      case "FAULTY" -> "Faulty";
      case "ACTIVE" -> "Active";
      case "INACTIVE" -> "Inactive";
      case "PLANNED" -> "Planned";
      case "OPEN" -> "Open";
      case "COMPLETED" -> "Completed";
      case "ASSIGNED" -> "Assigned";
      case "CLOSED" -> "Closed";
      case "UNASSIGNED" -> "Unassigned";
      case "PRESENT" -> "Present";
      case "ABSENT" -> "Absent";
      case "LATE" -> "Late";
      case "EXCUSED" -> "Excused";
      case "HIGH" -> "High";
      case "MEDIUM" -> "Medium";
      case "LOW" -> "Low";
      case "CRITICAL" -> "Critical";
      default -> raw;
    };
  }
  private static boolean isStatusField(String key){
    return List.of("status","session_status","allocation_status","attendance_status",
        "computer_status","computer_status_after","severity","is_active","assignment_state").contains(key);
  }
  private static boolean isIdentifier(String key) {
    String k=key.toLowerCase(Locale.ROOT);
    return k.equals("id") || k.endsWith("_id") || k.contains("code")
        || k.contains("phone") || k.contains("national_id") || k.equals("username")
        || k.contains("email") || k.contains("version");
  }
  private static void paintMerged(Row row,int last,String text,CellStyle style,Sheet sheet) {
    for (int j=0;j<=last;j++) {Cell cell=row.createCell(j);cell.setCellStyle(style);}
    row.getCell(0).setCellValue(text);
    if(last>0) sheet.addMergedRegion(new CellRangeAddress(row.getRowNum(),row.getRowNum(),0,last));
  }
  private static final class Styles {
    final CellStyle title,subtitle,metadata,filter,heading,textEven,textOdd,numericEven,numericOdd,
        dateEven,dateOdd,dateTimeEven,dateTimeOdd,empty,metricNumber,
        statusSuccess,statusDanger,statusWarning,statusNeutral;
    Styles(Workbook wb) {
      Font white=font(wb,(short)14,true,IndexedColors.WHITE.getIndex());
      Font section=font(wb,(short)10,true,IndexedColors.BLACK.getIndex());
      Font regular=font(wb,(short)10,false,IndexedColors.BLACK.getIndex());
      Font headings=font(wb,(short)10,true,IndexedColors.WHITE.getIndex());
      Font strong=font(wb,(short)11,true,IndexedColors.DARK_RED.getIndex());
      title=style(wb,white,IndexedColors.GREY_80_PERCENT,HorizontalAlignment.LEFT,false,false);
      subtitle=style(wb,section,IndexedColors.GREY_25_PERCENT,HorizontalAlignment.LEFT,false,false);
      metadata=style(wb,regular,IndexedColors.WHITE,HorizontalAlignment.LEFT,false,false);
      filter=style(wb,regular,IndexedColors.WHITE,HorizontalAlignment.LEFT,true,false);
      heading=style(wb,headings,IndexedColors.GREY_80_PERCENT,HorizontalAlignment.LEFT,true,true);
      textEven=style(wb,regular,IndexedColors.WHITE,HorizontalAlignment.LEFT,true,true);
      textOdd=style(wb,regular,IndexedColors.GREY_25_PERCENT,HorizontalAlignment.LEFT,true,true);
      numericEven=style(wb,regular,IndexedColors.WHITE,HorizontalAlignment.RIGHT,true,true);
      numericOdd=style(wb,regular,IndexedColors.GREY_25_PERCENT,HorizontalAlignment.RIGHT,true,true);
      metricNumber=style(wb,strong,IndexedColors.WHITE,HorizontalAlignment.RIGHT,false,true);
      String numberFormat = "#,##0.##";
      short numberFmt = wb.createDataFormat().getFormat(numberFormat);
      numericEven.setDataFormat(numberFmt);numericOdd.setDataFormat(numberFmt);
      metricNumber.setDataFormat(wb.createDataFormat().getFormat("#,##0"));
      dateEven=style(wb,regular,IndexedColors.WHITE,HorizontalAlignment.CENTER,true,true);
      dateOdd=style(wb,regular,IndexedColors.GREY_25_PERCENT,HorizontalAlignment.CENTER,true,true);
      short dateFmt=wb.createDataFormat().getFormat("dd/mm/yyyy");
      dateEven.setDataFormat(dateFmt);dateOdd.setDataFormat(dateFmt);
      dateTimeEven=style(wb,regular,IndexedColors.WHITE,HorizontalAlignment.CENTER,true,true);
      dateTimeOdd=style(wb,regular,IndexedColors.GREY_25_PERCENT,HorizontalAlignment.CENTER,true,true);
      short dateTimeFmt=wb.createDataFormat().getFormat("dd/mm/yyyy hh:mm");
      dateTimeEven.setDataFormat(dateTimeFmt);dateTimeOdd.setDataFormat(dateTimeFmt);
      empty=style(wb,regular,IndexedColors.WHITE,HorizontalAlignment.LEFT,false,false);
      statusSuccess=style(wb,font(wb,(short)10,true,IndexedColors.DARK_GREEN.getIndex()),
          IndexedColors.LIGHT_GREEN,HorizontalAlignment.LEFT,true,true);
      statusDanger=style(wb,font(wb,(short)10,true,IndexedColors.DARK_RED.getIndex()),
          IndexedColors.ROSE,HorizontalAlignment.LEFT,true,true);
      statusWarning=style(wb,font(wb,(short)10,true,IndexedColors.BROWN.getIndex()),
          IndexedColors.LIGHT_YELLOW,HorizontalAlignment.LEFT,true,true);
      statusNeutral=style(wb,font(wb,(short)10,true,IndexedColors.GREY_80_PERCENT.getIndex()),
          IndexedColors.GREY_25_PERCENT,HorizontalAlignment.LEFT,true,true);
    }
    private CellStyle statusStyle(String statusClass){
      return switch(statusClass){
        case "status-success" -> statusSuccess;
        case "status-danger" -> statusDanger;
        case "status-warning" -> statusWarning;
        default -> statusNeutral;
      };
    }
    private static Font font(Workbook wb,short pts,boolean bold,short color) {
      Font f=wb.createFont();f.setFontName(FONT_NAME);f.setFontHeightInPoints(pts);f.setBold(bold);f.setColor(color);return f;
    }
    private static CellStyle style(Workbook wb,Font f,IndexedColors background,
                                   HorizontalAlignment align,boolean wrap,boolean border) {
      CellStyle s=wb.createCellStyle();s.setFont(f);
      s.setFillForegroundColor(background.getIndex());s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
      s.setAlignment(align);s.setVerticalAlignment(VerticalAlignment.CENTER);s.setWrapText(wrap);
      if(border){s.setBorderBottom(BorderStyle.THIN);s.setBottomBorderColor(IndexedColors.GREY_25_PERCENT.getIndex());}
      s.setIndention((short)(align==HorizontalAlignment.LEFT?1:0));return s;
    }
  }
}
