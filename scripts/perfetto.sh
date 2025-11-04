#!/bin/bash

adb shell perfetto -o /data/misc/perfetto-traces/sf_trace.perfetto-trace \
  -t 15s -b 128mb \
  --txt \
  sched freq idle gfx view composition surfaceflinger wm am hal \
  --app=dev.starsend.demo.surfaceplayer

adb pull /data/misc/perfetto-traces/sf_trace.perfetto-trace

