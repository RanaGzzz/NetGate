---
name: android-performance
description: Android performance for CPU, RAM, battery, thermal management, profiling, and background-service efficiency. Use when optimizing app speed, memory, power, or background work.
---

# Android Performance

## When to Use

Use this skill when you:
- Profile CPU, memory, or power usage.
- Reduce battery drain or thermal load.
- Optimize background services or work.
- Investigate jank, leaks, or slow startup.

## Profiling Tools

- Use Android Studio CPU Profiler for real-time CPU and thread activity; record method/system traces.
- Use Memory Profiler for heap allocations and GC pressure.
- Use Power Profiler (ODPM) on supported devices for per-rail power.
- Use System Tracing / Perfetto for system-wide analysis.
- Use ProfilingManager for real-user profiles on Android 15+.
  - Sources: https://developer.android.com/studio/profile/cpu-profiler
  - https://developer.android.com/topic/performance/tracing

## CPU

- Avoid work on the main thread; use coroutines or background executors.
- Use `Trace` (beginSection/endSection) to mark slow regions.
- Cache and avoid repeated computation; deduplicate work.
- Use Simpleperf for flamegraphs when Systrace shows a hotspot.

## Memory

- Fix leaks: clear references, unregister listeners, cancel coroutines.
- Use `WeakReference` or lifecycle-aware collection where appropriate.
- Reduce allocations in hot paths; reuse buffers.
- Analyze heap dumps with Memory Profiler.
  - Source: https://developer.android.com/topic/performance/measuring-performance

## Battery and Power

- Batch network requests; avoid frequent wakeups.
- Use WorkManager with constraints (charging, network) for deferrable work.
- Release wakelocks promptly; prefer foreground service only when needed.
- Analyze with Battery Historian.
  - Sources: https://developer.android.com/topic/performance/power/battery-historian
  - https://developer.android.com/static/topic/performance/background-optimization

## Thermal

- Reduce sustained CPU/GPU load; throttle heavy work.
- Avoid keeping the screen on unnecessarily.
- Profile power rails to find thermal contributors (CPU Big/Mid/Little, GPU, cellular).

## Background Services

- Prefer WorkManager over long-running services for deferrable tasks.
- Foreground services must show a notification and do minimal work.
- Stop services promptly; drain queues on exit.
- Respect user battery restrictions (Unrestricted/Optimized/Restricted).
  - Source: https://developer.android.com/static/topic/performance/background-optimization

## Network Efficiency

- Prefetch and bundle requests; avoid short spikes.
- Use TrafficStats to measure transfer volume.
- Compress payloads; use caching.

## Checklist

- [ ] No heavy work on main thread.
- [ ] Leaks addressed; allocations minimized in hot paths.
- [ ] Background work uses WorkManager with constraints.
- [ ] Foreground services minimal and stopped promptly.
- [ ] Battery/thermal profiled with Power Profiler or Battery Historian.
- [ ] Traces captured for suspected slow paths.
