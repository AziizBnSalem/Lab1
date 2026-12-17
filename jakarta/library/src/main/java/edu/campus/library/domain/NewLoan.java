package edu.campus.library.domain;

import jakarta.validation.constraints.NotNull;

/** Request body of POST /api/loans. */
public record NewLoan(@NotNull Long bookId, @NotNull Long memberId) { }
