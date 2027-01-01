import http.server,urllib.parse
class H(http.server.BaseHTTPRequestHandler):
    def do_POST(s):
        b=s.rfile.read(int(s.headers['Content-Length'])).decode();open('/tmp/forms.txt','a').write(s.path[-60:]+' '+urllib.parse.unquote_plus(b)[:20000]+'\n====\n');s.send_response(200);s.end_headers();s.wfile.write(b'ok')
    def log_message(s,*a):pass
http.server.ThreadingHTTPServer(('0.0.0.0',8803),H).serve_forever()
