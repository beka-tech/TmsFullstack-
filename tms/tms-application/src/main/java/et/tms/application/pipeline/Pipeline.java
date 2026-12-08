package et.tms.application.pipeline;

public final class Pipeline {
  private Pipeline() {
  }

  /** Every handle() method of every RequestHandler bean. */
  public static final String HANDLERS = "execution(* et.tms.application.pipeline"
      + ".RequestHandler+.handle(..))";
}
