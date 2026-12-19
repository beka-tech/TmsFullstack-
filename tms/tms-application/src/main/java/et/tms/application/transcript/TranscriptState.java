package et.tms.application.transcript;

/* QUEUED -> PROCESSING -> (READY | FAILED ). Nothing goes backwards.  */
public enum TranscriptState {
  QUEUED,
  PROCESSING,
  READY,
  FAILED

}
