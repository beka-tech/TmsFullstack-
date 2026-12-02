package et.tms.api.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@Component
public class VersionHeadersInterceptor implements HandlerInterceptor {

    public static final String SUPPORTED = "1.0, 2.0";

    @Override
    public boolean preHandle(
            HttpServletRequest request,
            HttpServletResponse response,
            Object handler) {

        response.setHeader("api-supported-versions", SUPPORTED);

        String path = request.getRequestURI();

        if (path.startsWith("/api/v1/")) {

            String successor = ServletUriComponentsBuilder
                    .fromRequestUri(request)
                    .replacePath("/api/v2/" + path.substring(8))
                    .toUriString();

            response.addHeader(
                    HttpHeaders.LINK,
                    "<" + successor + ">; rel=\"successor-version\""
            );
        }

        return true;
    }
}
