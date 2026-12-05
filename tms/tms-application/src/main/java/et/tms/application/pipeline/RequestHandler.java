package et.tms.application.pipeline;

/**
 * One use case. Commands change state, queries only read; both are
 * handled the same way, so the aspects below wrap every handler.
 */
public interface RequestHandler<C, R> {
  R handle(C request);
}
