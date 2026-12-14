#!/usr/bin/env python3
"""Static regression checks for the canonical Glass Timetable schedule."""
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "app/src/main/java/com/glasstimetable/app/ScheduleData.java"
source = JAVA.read_text(encoding="utf-8")

block_match = re.search(r"SUBJECTS\s*=\s*\{(.*?)\n\s*\};", source, re.S)
assert block_match, "SUBJECTS matrix not found"
rows = re.findall(r"\{([^{}]*)\}", block_match.group(1), re.S)
actual = [re.findall(r'"([^"\\]*(?:\\.[^"\\]*)*)"', row) for row in rows]
expected = [
    [],
    ["История", "Русский язык", "Обзор", "Физика", "Химия"],
    ["Русский язык", "Английский", "История", "Литература", "Геометрия"],
    ["Русский язык", "Физика", "Литература", "География", "Алгебра"],
    ["Алгебра", "География", "Информатика · 1 группа", "Химия", "Биология"],
    ["Информатика · 1 группа", "Алгебра", "Английский · 1 группа", "Геометрия", "Статистика", "Общество"],
    ["Физика", "Биология", "Английский · 1 группа"],
]
assert actual == expected, f"Subject order mismatch.\nActual: {actual!r}"

assert "return calendarDay - Calendar.SUNDAY;" in source, "Calendar offset fix missing"
assert "if (calendarDay < Calendar.SUNDAY || calendarDay > Calendar.SATURDAY)" in source
assert "SUBJECTS[index].clone()" in source
assert "FIRST_LESSON_START = 9 * 60 + 25" in source
assert "LESSON_DURATION_MINUTES = 40" in source
assert "BREAK_DURATION_MINUTES = 15" in source

start = 9 * 60 + 25
interval = 40 + 15
times = [(start + i * interval, start + i * interval + 40) for i in range(6)]
formatted = [f"{a//60:02d}:{a%60:02d}–{b//60:02d}:{b%60:02d}" for a, b in times]
assert formatted == [
    "09:25–10:05", "10:20–11:00", "11:15–11:55",
    "12:10–12:50", "13:05–13:45", "14:00–14:40",
]

print("PASS: all 7 day slots and first-group subject orders")
print("PASS: Calendar.DAY_OF_WEEK -> zero-based day index")
print("PASS: lesson start/duration/break and all six bell times")
