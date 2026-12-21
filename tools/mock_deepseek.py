"""本地联调用的 OpenAI/DeepSeek 兼容 mock 服务（仅用于验收拍照识别流程）。
监听 0.0.0.0:8765；模拟器通过 http://10.0.2.2:8765/chat/completions 访问。
通过同目录的 mock_mode.txt 切换返回：food（默认）/ notfood / error401 / error500 / badjson / timeout。
"""
import json
import os
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

BASE = os.path.dirname(os.path.abspath(__file__))
MODE_FILE = os.path.join(BASE, "mock_mode.txt")


def mode():
    try:
        with open(MODE_FILE, "r", encoding="utf-8") as f:
            return f.read().strip() or "food"
    except Exception:
        return "food"


FOOD = {
    "is_food": True,
    "foods": [
        {"name": "米饭", "portion": "约150g（1小碗）", "kcal_low": 170, "kcal_high": 220, "kcal_conservative": 215},
        {"name": "番茄炒蛋", "portion": "约200g", "kcal_low": 220, "kcal_high": 320, "kcal_conservative": 285},
        {"name": "清炒西兰花", "portion": "约150g", "kcal_low": 100, "kcal_high": 160, "kcal_conservative": 135},
    ],
    "total_kcal_low": 490,
    "total_kcal_high": 700,
    "total_kcal_conservative": 635,
    "confidence": "medium",
    "note": "按家常少油估算；米饭份量以常见小碗为参考。",
}


class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, fmt, *args):
        print("[mock] " + fmt % args, flush=True)

    def _send(self, code, obj):
        data = json.dumps(obj, ensure_ascii=False).encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        if self.path.startswith("/health"):
            body = b"ok"
            self.send_response(200)
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)
        else:
            self._send(404, {"error": {"message": "not found"}})

    def do_POST(self):
        length = int(self.headers.get("Content-Length", "0"))
        raw = self.rfile.read(length) if length > 0 else b"{}"
        try:
            req = json.loads(raw.decode("utf-8"))
        except Exception:
            self._send(400, {"error": {"message": "invalid json"}})
            return
        if not self.path.startswith("/chat/completions"):
            self._send(404, {"error": {"message": "unknown path"}})
            return
        has_image = False
        for m in req.get("messages", []):
            c = m.get("content")
            if isinstance(c, list):
                for part in c:
                    if isinstance(part, dict) and part.get("type") == "image_url":
                        has_image = True
        auth = self.headers.get("Authorization", "")
        if self.path.startswith("/chat/completions-authfail") or mode() == "error401":
            self._send(401, {"error": {"message": "Authentication Fails (invalid api key)"}})
            return
        if mode() == "error500":
            self._send(500, {"error": {"message": "internal mock error"}})
            return
        if not has_image:
            content = "连接成功"
        else:
            md = mode()
            if md == "notfood":
                content = json.dumps({"is_food": False, "foods": [], "total_kcal_low": 0, "total_kcal_high": 0,
                                      "total_kcal_conservative": 0, "confidence": "low",
                                      "note": "照片里没有可辨认的食物"}, ensure_ascii=False)
            elif md == "badjson":
                content = "这张图看起来是一份饭，但我无法给出结构化结果。"
            elif md == "timeout":
                time.sleep(100)
                return
            elif md == "slow":
                time.sleep(2.2)
                content = json.dumps(FOOD, ensure_ascii=False)
            else:
                content = json.dumps(FOOD, ensure_ascii=False)
        print("[mock] image=%s mode=%s auth=%s -> ok" % (has_image, mode(), "yes" if auth else "no"), flush=True)
        self._send(200, {
            "id": "mock-" + str(int(time.time())),
            "object": "chat.completion",
            "created": int(time.time()),
            "model": req.get("model", "deepseek-flash"),
            "choices": [{"index": 0, "message": {"role": "assistant", "content": content}, "finish_reason": "stop"}],
            "usage": {"prompt_tokens": 10, "completion_tokens": 10, "total_tokens": 20},
        })


if __name__ == "__main__":
    server = ThreadingHTTPServer(("0.0.0.0", 8765), Handler)
    print("[mock] listening on 0.0.0.0:8765", flush=True)
    server.serve_forever()
