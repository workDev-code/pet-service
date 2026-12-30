package com.example.petservice.common;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

/** Normalizes page/size query parameters so every list endpoint behaves the same. */
public final class PageRequests {
  public static final int DEFAULT_PAGE = 0;
  public static final int DEFAULT_SIZE = 10;
  public static final int MAX_SIZE = 100;

  private PageRequests() {}

  public static Pageable of(int page, int size) {
    return PageRequest.of(clampPage(page), clampSize(size));
  }

  public static int clampPage(int page) {
    return Math.max(page, 0);
  }

  public static int clampSize(int size) {
    return Math.min(Math.max(size, 1), MAX_SIZE);
  }
}
