package et.tms.api.ratelimit;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class ApiKeyResolverTests {
  @Test
  void configuredKeysSelectTheirOwnTiersAndBuckets() {
    var resolver = new ApiKeyResolver("free-test", "paid-test");
    var free = resolver.resolve(request("free-test"));
    var paid = resolver.resolve(request("paid-test"));

    assertThat(free.tier()).isEqualTo(ApiKeyTier.FREE);
    assertThat(paid.tier()).isEqualTo(ApiKeyTier.PAID);
    assertThat(paid.partition()).isNotEqualTo(free.partition());
  }

  @Test
  void unknownMissingAndBlankKeysUseTheSameAnonymousBucket() {
    var resolver = new ApiKeyResolver("", "");
    var anonymous = resolver.resolve(new MockHttpServletRequest());

    assertThat(anonymous.tier()).isEqualTo(ApiKeyTier.ANONYMOUS);
    assertThat(resolver.resolve(request(""))).isEqualTo(anonymous);
    assertThat(resolver.resolve(request("unknown"))).isEqualTo(anonymous);
  }

  @Test
  void aKeyCannotBelongToBothTiers() {
    assertThatIllegalArgumentException().isThrownBy(() -> new ApiKeyResolver("same", "same"));
  }

  private static MockHttpServletRequest request(String key) {
    var request = new MockHttpServletRequest();
    request.addHeader("X-Api-Key", key);
    return request;
  }
}
