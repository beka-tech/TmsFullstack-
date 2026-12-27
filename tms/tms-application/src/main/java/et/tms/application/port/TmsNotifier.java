package et.tms.application.port;

import java.math.BigDecimal;

/**
 * Typed push notifications. Method names are the contract; the
 * transport (WebSocket today) is hidden behind them.
 */
public interface TmsNotifier {
  void transcriptReady(long studentId, String reportId,
      String downloadUrl);

  void courseUpdate(String courseCode, String message);

  void gradePosted(String courseCode, long studentId, BigDecimal grade);
}
