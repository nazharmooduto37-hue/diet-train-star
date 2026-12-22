"""本地联调用的 OpenAI/DeepSeek 兼容 mock 服务（仅用于验收拍照识别流程）。
监听 0.0.0.0:8765；模拟器通过 http://10.0.2.2:8765/chat/completions 访问。
通过同目录的 mock_mode.txt 切换返回：
  food（默认）/ ambiguous（包子还是馒头，追问后按回答重算）/ slow / notfood / error401 / error500 / badjson / timeout。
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
    "needs_clarification": False,
    "clarify_question": "",
    "clarify_options": [],
    "foods": [
        {"name": "米饭", "portion": "约150g（1小碗）", "kcal_low": 170, "kcal_high": 220, "kcal_conservative": 215,
         "protein_g": 4, "fat_g": 1, "carbs_g": 41},
        {"name": "番茄炒蛋", "portion": "约200g", "kcal_low": 220, "kcal_high": 320, "kcal_conservative": 285,
         "protein_g": 14, "fat_g": 18, "carbs_g": 12},
        {"name": "清炒西兰花", "portion": "约150g", "kcal_low": 100, "kcal_high": 160, "kcal_conservative": 135,
         "protein_g": 6, "fat_g": 6, "carbs_g": 10},
    ],
    "total_kcal_low": 490,
    "total_kcal_high": 700,
    "total_kcal_conservative": 635,
    "confidence": "medium",
    "note": "按家常少油估算；米饭份量以常见小碗为参考。",
}

# 模糊示例：鸡蛋 + 豆浆 + 包子/馒头
AMBIGUOUS_FIRST = {
    "is_food": True,
    "needs_clarification": True,
    "clarify_question": "图中的主食是包子还是馒头？",
    "clarify_options": ["包子", "馒头"],
    "foods": [
        {"name": "鸡蛋", "portion": "1个（约50g）", "kcal_low": 60, "kcal_high": 95, "kcal_conservative": 75,
         "protein_g": 6, "fat_g": 5, "carbs_g": 1},
        {"name": "豆浆", "portion": "1杯（约250ml）", "kcal_low": 70, "kcal_high": 170, "kcal_conservative": 110,
         "protein_g": 7, "fat_g": 4, "carbs_g": 10},
        {"name": "包子或馒头", "portion": "1个（约100g）", "kcal_low": 180, "kcal_high": 300, "kcal_conservative": 230,
         "protein_g": 8, "fat_g": 6, "carbs_g": 40},
    ],
    "total_kcal_low": 310,
    "total_kcal_high": 565,
    "total_kcal_conservative": 415,
    "confidence": "low",
    "note": "鸡蛋做法和豆浆含糖量也会影响数值，可在下方一并补充；暂按水煮蛋、无糖豆浆和普通发酵面食估算。",
}

AMBIGUOUS_FINAL = {
    "is_food": True,
    "needs_clarification": False,
    "clarify_question": "",
    "clarify_options": [],
    "foods": [
        {"name": "鸡蛋", "portion": "1个（约50g，水煮）", "kcal_low": 60, "kcal_high": 95, "kcal_conservative": 75,
         "protein_g": 6, "fat_g": 5, "carbs_g": 1},
        {"name": "豆浆", "portion": "1杯（约250ml，按无糖估算）", "kcal_low": 70, "kcal_high": 130, "kcal_conservative": 100,
         "protein_g": 7, "fat_g": 4, "carbs_g": 7},
        {"name": "馒头", "portion": "1个（约100g）", "kcal_low": 200, "kcal_high": 260, "kcal_conservative": 230,
         "protein_g": 7, "fat_g": 1, "carbs_g": 48},
    ],
    "total_kcal_low": 330,
    "total_kcal_high": 485,
    "total_kcal_conservative": 405,
    "confidence": "medium",
    "note": "已按你确认的馒头重新估算；豆浆按无糖处理，若加糖可再补充。",
}

AMBIGUOUS_FINAL_BAOZI = {
    "is_food": True,
    "needs_clarification": False,
    "clarify_question": "",
    "clarify_options": [],
    "foods": [
        {"name": "鸡蛋", "portion": "1个（约50g，水煮）", "kcal_low": 60, "kcal_high": 95, "kcal_conservative": 75,
         "protein_g": 6, "fat_g": 5, "carbs_g": 1},
        {"name": "豆浆", "portion": "1杯（约250ml，按无糖估算）", "kcal_low": 70, "kcal_high": 130, "kcal_conservative": 100,
         "protein_g": 7, "fat_g": 4, "carbs_g": 7},
        {"name": "猪肉包子", "portion": "1个（约100g）", "kcal_low": 200, "kcal_high": 300, "kcal_conservative": 245,
         "protein_g": 9, "fat_g": 10, "carbs_g": 32},
    ],
    "total_kcal_low": 330,
    "total_kcal_high": 525,
    "total_kcal_conservative": 420,
    "confidence": "medium",
    "note": "已按你确认的猪肉包子重新估算；豆浆按无糖处理，若加糖可再补充。",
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
        has_assistant = False
        followup_text = ""
        for m in req.get("messages", []):
            if m.get("role") == "assistant":
                has_assistant = True
            c = m.get("content")
            if isinstance(c, list):
                for part in c:
                    if isinstance(part, dict) and part.get("type") == "image_url":
                        has_image = True
            elif isinstance(c, str) and "用户澄清" in c:
                followup_text += c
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
            elif md in ("ambiguous", "ambiguous_baozi"):
                if has_assistant or followup_text:
                    use_baozi = (md == "ambiguous_baozi") or ("包子" in followup_text and "馒头" not in followup_text)
                    content = json.dumps(AMBIGUOUS_FINAL_BAOZI if use_baozi else AMBIGUOUS_FINAL, ensure_ascii=False)
                else:
                    content = json.dumps(AMBIGUOUS_FIRST, ensure_ascii=False)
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
