package et.tms.api.controller.v2;

import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import org.springframework.web.util.UriComponents;

/** Builds the hrefs that v2 responses carry. Paths only, no host. */
final class V2Links {
  private V2Links() {
  }

  /** The current URL with page and pageSize replaced. */
  static String page(int page, int pageSize) {
    UriComponents uri = ServletUriComponentsBuilder.fromCurrentRequest()
        .replaceQueryParam("page", page)
        .replaceQueryParam("pageSize", pageSize)
        .build();
    return uri.getPath() + "?" + uri.getQuery();
  }
}