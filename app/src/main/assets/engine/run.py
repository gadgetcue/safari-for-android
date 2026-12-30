"""Starts yt-dlp for Safari. argv is yt-dlp's own."""
import os
import subprocess
import sys

home = os.environ["SAFARI_ENGINE"]
linker = os.environ.get("SAFARI_LINKER")

# Its own process group, so stopping a download also stops FFmpeg
try:
    os.setpgrp()
except OSError:
    pass
sys.stderr.write("SAFARI_PID %d\n" % os.getpid())
sys.stderr.flush()

if linker:
    # Android 10 and later won't run a downloaded program directly, only through the system's linker
    original = subprocess.Popen.__init__

    def started(self, args, *rest, **options):
        if isinstance(args, (list, tuple)) and str(args[0]).startswith(home):
            args = [linker] + list(args)
        original(self, args, *rest, **options)

    subprocess.Popen.__init__ = started

sys.path.insert(0, os.path.join(home, "yt-dlp"))
import yt_dlp  # noqa: E402

yt_dlp.main()
