#!/usr/bin/env bash
# Runs Patrol stress tests while sampling OS-level CPU, GPU, RAM, and Battery metrics.
# Usage (from package root or example/):
#   bash example/tool/patrol_stress_metrics.sh android [device_id]
#   bash example/tool/patrol_stress_metrics.sh ios [device_id] [--trace]
set -euo pipefail

PLATFORM="${1:-android}"
DEVICE_ID="${2:-}"
TRACE_FLAG="${3:-}"
if [[ "$DEVICE_ID" == "--trace" ]]; then
  TRACE_FLAG="--trace"
  DEVICE_ID=""
fi
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
EXAMPLE_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
APP_PKG="uz.plugin.video_player_example"
IOS_PROC="Runner.app/Runner"
TARGET_TEST="patrol_test/stress_performance_test.dart"
REPORT_DIR="$EXAMPLE_DIR/build/stress_reports"
mkdir -p "$REPORT_DIR"
STAMP="$(date +%Y%m%d_%H%M%S)"
REPORT_FILE="$REPORT_DIR/stress_${PLATFORM}_${STAMP}.log"

cd "$EXAMPLE_DIR"

if [[ "$PLATFORM" == "android" ]]; then
  echo "=== Android Stress & Resource Profiler ===" | tee "$REPORT_FILE"
  adb wait-for-device

  echo "[1/4] Resetting gfxinfo and batterystats..." | tee -a "$REPORT_FILE"
  adb shell dumpsys gfxinfo "$APP_PKG" reset >/dev/null 2>&1 || true
  adb shell dumpsys batterystats --reset >/dev/null 2>&1 || true

  SAMPLE_PID=""
  cleanup() {
    if [[ -n "$SAMPLE_PID" ]] && kill -0 "$SAMPLE_PID" 2>/dev/null; then
      kill "$SAMPLE_PID" 2>/dev/null || true
      wait "$SAMPLE_PID" 2>/dev/null || true
    fi
  }
  trap cleanup EXIT

  # Background sampler for CPU% and PSS/RSS while Patrol runs.
  (
    while true; do
      PID="$(adb shell pidof "$APP_PKG" 2>/dev/null | tr -d '\r' || true)"
      if [[ -n "$PID" ]]; then
        CPU_LINE="$(adb shell top -b -n 1 -p "$PID" 2>/dev/null | tail -n 1 | tr -d '\r' || true)"
        MEM_LINE="$(adb shell dumpsys meminfo "$PID" 2>/dev/null | grep -E "TOTAL PSS:|TOTAL RSS:" | tr '\n' ' ' | tr -d '\r' || true)"
        echo "[SAMPLE $(date +%H:%M:%S)] $CPU_LINE | $MEM_LINE" >> "$REPORT_FILE"
      fi
      sleep 3
    done
  ) &
  SAMPLE_PID=$!

  echo "[2/4] Running Patrol stress tests ($TARGET_TEST)..." | tee -a "$REPORT_FILE"
  PATROL_ARGS=(-t "$TARGET_TEST" --show-flutter-logs)
  if [[ -n "$DEVICE_ID" ]]; then
    PATROL_ARGS+=(-d "$DEVICE_ID")
  fi
  patrol test "${PATROL_ARGS[@]}" 2>&1 | tee -a "$REPORT_FILE"

  cleanup
  SAMPLE_PID=""

  echo "[3/4] Collecting GPU framestats (dumpsys gfxinfo)..." | tee -a "$REPORT_FILE"
  adb shell dumpsys gfxinfo "$APP_PKG" 2>/dev/null | grep -A 25 "Stats since:" | tee -a "$REPORT_FILE" || true

  echo "[4/4] Collecting Battery stats (dumpsys batterystats)..." | tee -a "$REPORT_FILE"
  adb shell dumpsys batterystats "$APP_PKG" 2>/dev/null | grep -E "Estimated power use|Uid |Wake lock|Audio|Video|Cpu:" | head -n 40 | tee -a "$REPORT_FILE" || true

  echo "Report saved to: $REPORT_FILE"

elif [[ "$PLATFORM" == "ios" ]]; then
  echo "=== iOS Simulator Stress & Resource Profiler ===" | tee "$REPORT_FILE"
  echo "NOTE: iOS Simulator has no real hardware battery or Metal GPU power counters;" | tee -a "$REPORT_FILE"
  echo "      use a physical device + Instruments (Energy Log / Metal System Trace) for real GPU/Battery." | tee -a "$REPORT_FILE"

  SAMPLE_PID=""
  XCTRACE_PID=""
  cleanup() {
    if [[ -n "$SAMPLE_PID" ]] && kill -0 "$SAMPLE_PID" 2>/dev/null; then
      kill "$SAMPLE_PID" 2>/dev/null || true
      wait "$SAMPLE_PID" 2>/dev/null || true
    fi
    if [[ -n "$XCTRACE_PID" ]] && kill -0 "$XCTRACE_PID" 2>/dev/null; then
      kill -INT "$XCTRACE_PID" 2>/dev/null || true
      wait "$XCTRACE_PID" 2>/dev/null || true
    fi
  }
  trap cleanup EXIT

  # Background sampler for Simulator Runner CPU% and RSS RAM.
  (
    while true; do
      PS_LINE="$(ps -Ao pid,%cpu,rss,comm | grep "$IOS_PROC" | grep -v grep | head -n 1 || true)"
      if [[ -n "$PS_LINE" ]]; then
        echo "[SAMPLE $(date +%H:%M:%S)] $PS_LINE (rss in KB)" >> "$REPORT_FILE"
      fi
      sleep 3
    done
  ) &
  SAMPLE_PID=$!

  if [[ "$TRACE_FLAG" == "--trace" ]] && command -v xcrun >/dev/null 2>&1; then
    TRACE_OUT="$REPORT_DIR/ios_sim_${STAMP}.trace"
    echo "[*] Recording xctrace (Time Profiler) to $TRACE_OUT..." | tee -a "$REPORT_FILE"
    BOOTED_UDID="$(xcrun simctl list devices booted | grep -Eo '[0-9A-F-]{36}' | head -n 1 || true)"
    if [[ -n "$BOOTED_UDID" ]]; then
      xcrun xctrace record --template "Time Profiler" --device "$BOOTED_UDID" --all-processes --output "$TRACE_OUT" >/dev/null 2>&1 &
      XCTRACE_PID=$!
    fi
  fi

  echo "[1/2] Running Patrol stress tests ($TARGET_TEST)..." | tee -a "$REPORT_FILE"
  if [[ -z "$DEVICE_ID" ]] && command -v xcrun >/dev/null 2>&1; then
    DEVICE_ID="$(xcrun simctl list devices booted | grep -Eo '[0-9A-F-]{36}' | head -n 1 || true)"
  fi
  PATROL_ARGS=(-t "$TARGET_TEST" --show-flutter-logs)
  if [[ -n "$DEVICE_ID" ]]; then
    PATROL_ARGS+=(-d "$DEVICE_ID")
  fi
  patrol test "${PATROL_ARGS[@]}" 2>&1 | tee -a "$REPORT_FILE"

  cleanup
  SAMPLE_PID=""
  XCTRACE_PID=""

  echo "[2/2] Summarizing [STRESS_METRICS] (UI/CPU build, GPU/Raster frame times, Dart RSS)..." | tee -a "$REPORT_FILE"
  grep "\[STRESS_METRICS\]" "$REPORT_FILE" || true
  echo "Report saved to: $REPORT_FILE"

else
  echo "Unsupported platform '$PLATFORM'. Use 'android' or 'ios'." >&2
  exit 1
fi
