/**
 * Root package for ChalkNBoard.
 *
 * <p>All sub-packages are null-marked by default via JSpecify {@code @NullMarked}.
 * Every reference type is assumed <em>non-null</em> unless explicitly annotated
 * {@code @Nullable}.  NullAway (Error Prone plug-in) enforces this contract at
 * compile time and emits warnings for un-annotated nullability violations.
 *
 * <h2>Convention</h2>
 * <ul>
 *   <li>Omit {@code @NonNull} — it is the default inside {@code @NullMarked} scope.</li>
 *   <li>Use {@code @Nullable} only where {@code null} is a <em>valid</em> value
 *       (optional fields, end-of-sequence sentinels, JPA-managed IDs before persist, etc.).</li>
 *   <li>Never return {@code null} from a method that is not annotated {@code @Nullable};
 *       return {@link java.util.Optional} or an empty collection instead.</li>
 * </ul>
 */
@NullMarked
package com.chalknboard;

import org.jspecify.annotations.NullMarked;
