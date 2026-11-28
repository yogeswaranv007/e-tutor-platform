import { test } from "node:test";
import assert from "node:assert/strict";
import { classroomWindow } from "../node_modules/.tmp/checkout-diagnostics/classroom.js";

const lesson = { status: "CONFIRMED", start: "2026-11-29T10:00:00Z", end: "2026-11-29T10:30:00Z" };

test("classroom opens at lesson start and closes at lesson end", () => {
  assert.equal(classroomWindow(lesson, Date.parse(lesson.start) - 1), "upcoming");
  assert.equal(classroomWindow(lesson, Date.parse(lesson.start)), "open");
  assert.equal(classroomWindow(lesson, Date.parse(lesson.end) - 1), "open");
  assert.equal(classroomWindow(lesson, Date.parse(lesson.end)), "ended");
});

test("unconfirmed and closed bookings cannot show a join action", () => {
  for (const status of ["PENDING_PAYMENT", "CANCELLED", "EXPIRED", "COMPLETED"]) {
    assert.equal(classroomWindow({ ...lesson, status }, Date.parse(lesson.start)), "closed");
  }
});
