"""Local guide import. Only use videos you have permission to download."""
import re
import secrets
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path
from http.server import BaseHTTPRequestHandler, HTTPServer

token=secrets.token_urlsafe(32)


class Handler(BaseHTTPRequestHandler):
    def do_GET(self):
        if self.path!='/':
            return self.send_error(404)
        data=Path(__file__).with_name('index.html').read_bytes()
        self.send_response(200)
        self.send_header('Content-Type','text/html; charset=utf-8')
        self.send_header('Content-Length',str(len(data)))
        self.send_header('X-Frame-Options','DENY')
        self.end_headers()
        self.wfile.write(data)

    def do_POST(self):
        if self.headers.get('X-Trail')!=token or not re.fullmatch('/guide/[A-Za-z0-9_-]{11}',self.path):
            return self.send_error(403)
        with tempfile.TemporaryDirectory() as directory:
            target=Path(directory,'video.mp4')
            args=[sys.executable,'-m','yt_dlp','--ignore-config','--no-playlist','--no-cache-dir',
                  '--match-filter','!is_live & duration <= 14400','--max-filesize','384M',
                  '-f','bestvideo[ext=mp4][vcodec^=avc1][height<=480][protocol=https]',
                  '-o',str(target),'https://www.youtube.com/watch?v='+self.path[-11:]]
            try:
                subprocess.run(args,timeout=480,check=True)
            except subprocess.SubprocessError:
                return self.send_error(502)
            if not target.is_file() or not 0<target.stat().st_size<=384*1024**2:
                return self.send_error(413)
            self.send_response(200)
            self.send_header('Content-Type','video/mp4')
            self.send_header('Cache-Control','no-store')
            self.send_header('Content-Length',str(target.stat().st_size))
            self.end_headers()
            with target.open('rb') as f:
                shutil.copyfileobj(f,self.wfile)


if __name__=='__main__':
    with HTTPServer(('127.0.0.1',8765), Handler) as server:
        print('Open http://127.0.0.1:8765/#'+token,flush=True)
        server.serve_forever()
