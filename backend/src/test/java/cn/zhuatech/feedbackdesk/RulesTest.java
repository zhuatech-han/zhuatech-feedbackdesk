package cn.zhuatech.feedbackdesk;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDateTime;
import java.util.*;
import org.junit.jupiter.api.Test;

class RulesTest {
  @Test
  void expiry() {
    var t = LocalDateTime.now();
    assertTrue(Book.expired(t, t));
    assertFalse(Book.expired(t, t.minusSeconds(1)));
    assertTrue(Book.expired(t, t.plusDays(1)));
  }

  @Test
  void zero() {
    assertTrue(Book.exhausted(0, 0));
  }

  @Test
  void limit() {
    assertTrue(Book.exhausted(2, 2));
    assertFalse(Book.exhausted(2, 1));
  }

  @Test
  void badImage() {
    assertThrows(Problem.class, () -> Pictures.clean("U1ZH"));
  }

  @Test
  void large() {
    assertThrows(Problem.class, () -> Pictures.clean("a".repeat(2800000)));
  }

  @Test
  void bounds() {
    assertThrows(Problem.class, () -> Book.range(Map.of("q", "-1"), "q", 0, 100));
  }

  @Test
  void password() {
    assertThrows(Problem.class, () -> Rules.password("密".repeat(25)));
  }

  @Test
  void blank() {
    assertThrows(Problem.class, () -> Book.body(Map.of("body", "  ")));
  }

  @Test
  void longText() {
    assertThrows(Problem.class, () -> Book.body(Map.of("body", "文".repeat(2001))));
  }

  @Test
  void lines() {
    assertEquals("a\nb", Book.body(Map.of("body", " a\nb ")));
  }
}
