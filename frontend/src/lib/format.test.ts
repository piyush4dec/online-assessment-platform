import { describe, expect, it } from "vitest";
import {
  formatClock,
  formatDateTime,
  formatDuration,
  formatNumber,
  fromLocalInputValue,
  titleCase,
  toLocalInputValue,
} from "./format";

describe("formatDuration", () => {
  it("formats mm:ss and h:mm:ss", () => {
    expect(formatDuration(0)).toBe("00:00");
    expect(formatDuration(65)).toBe("01:05");
    expect(formatDuration(3661)).toBe("1:01:01");
  });

  it("guards against nullish and negative input", () => {
    expect(formatDuration(null)).toBe("—");
    expect(formatDuration(undefined)).toBe("—");
    expect(formatDuration(-10)).toBe("00:00");
  });
});

describe("formatClock", () => {
  it("converts milliseconds and rounds up", () => {
    expect(formatClock(0)).toBe("00:00");
    expect(formatClock(1)).toBe("00:01");
    expect(formatClock(59_100)).toBe("01:00");
  });
});

describe("formatNumber", () => {
  it("formats with a fixed precision and falls back to em dash", () => {
    expect(formatNumber(12.345)).toBe("12.35");
    expect(formatNumber(5, 0)).toBe("5");
    expect(formatNumber(null)).toBe("—");
  });
});

describe("formatDateTime", () => {
  it("returns an em dash for invalid input", () => {
    expect(formatDateTime(null)).toBe("—");
    expect(formatDateTime("not-a-date")).toBe("—");
  });
});

describe("local input round-trip", () => {
  it("serialises and parses back to the same instant", () => {
    const iso = "2026-03-04T09:30:00.000Z";
    const local = toLocalInputValue(iso);
    expect(local).not.toBe("");
    expect(fromLocalInputValue(local)).toBe(new Date(local).toISOString());
  });

  it("handles empty values", () => {
    expect(toLocalInputValue(null)).toBe("");
    expect(fromLocalInputValue("")).toBeNull();
  });
});

describe("titleCase", () => {
  it("title-cases underscored tokens", () => {
    expect(titleCase("MCQ_SINGLE")).toBe("Mcq Single");
  });
});
