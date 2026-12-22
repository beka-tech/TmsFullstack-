package et.tms.application.transcript.port;

import et.tms.application.transcript.TranscriptRequest;

/* 
    This Queuing Contract and Implemented by BoundedTranscripts 
*/

/** Hands work to the background worker without waiting for it. */
public interface TranscriptQueue {
  /** False when the queue is full; the caller must not block. */
  boolean offer(TranscriptRequest request);
}
