"""Stand-in for OBS in the automatic test. Speaks obs-websocket 5 on this computer only.

Usage: py fake_obs.py <config.json> <log.txt>
Stops by itself after 15 minutes.
"""
import base64, hashlib, json, os, secrets, socket, struct, sys, threading, time

config_path, log_path = sys.argv[1:3]
PASSWORD = secrets.token_hex(8)
server = socket.create_server(("127.0.0.1", 0))
with open(config_path, "w") as f:
    json.dump({"server_enabled": True, "server_port": server.getsockname()[1], "server_password": PASSWORD}, f)
log = open(log_path, "w", buffering=1)

state = {"rec": False, "paused": False, "buffer": False, "scene": "Build cam", "start": 0.0, "frames": 0}
SCENES = ["Starting soon", "Build cam", "Break"]


def b64sha(text):
    return base64.b64encode(hashlib.sha256(text.encode()).digest()).decode()


def read_exact(conn, n):
    data = b""
    while len(data) < n:
        part = conn.recv(n - len(data))
        if not part:
            raise ConnectionError
        data += part
    return data


def read_message(conn):
    while True:
        head = read_exact(conn, 2)
        size = head[1] & 127
        if size == 126:
            size = struct.unpack(">H", read_exact(conn, 2))[0]
        elif size == 127:
            size = struct.unpack(">Q", read_exact(conn, 8))[0]
        mask = read_exact(conn, 4)
        data = bytes(b ^ mask[i % 4] for i, b in enumerate(read_exact(conn, size)))
        if head[0] & 15 == 8:
            raise ConnectionError
        if head[0] & 15 == 1:
            return json.loads(data)


def send(conn, message):
    data = json.dumps(message).encode()
    head = bytes([0x81, len(data)]) if len(data) < 126 else b"\x81\x7e" + struct.pack(">H", len(data))
    conn.sendall(head + data)


def answer(kind, data):
    """Returns (ok, code, comment, responseData)."""
    ok = (True, 100, "", {})
    if kind == "GetRecordStatus":
        seconds = int(time.time() - state["start"]) if state["rec"] else 0
        return True, 100, "", {"outputActive": state["rec"], "outputPaused": state["paused"],
                               "outputTimecode": "00:%02d:%02d.500" % divmod(seconds, 60)}
    if kind == "GetStats":
        state["frames"] += 60
        return True, 100, "", {"outputSkippedFrames": 0, "renderSkippedFrames": 0,
                               "outputTotalFrames": state["frames"], "availableDiskSpace": 280000.0}
    if kind == "GetSceneList":
        return True, 100, "", {"currentProgramSceneName": state["scene"],
                               "scenes": [{"sceneIndex": i, "sceneName": s} for i, s in enumerate(reversed(SCENES))]}
    if kind == "GetReplayBufferStatus":
        return True, 100, "", {"outputActive": state["buffer"]}
    log.write(kind + " " + json.dumps(data) + "\n")
    if kind == "StartRecord":
        if state["rec"]:
            return False, 500, "Already recording", {}
        state.update(rec=True, paused=False, start=time.time())
    elif kind == "StopRecord":
        if not state["rec"]:
            return False, 501, "Not recording", {}
        state.update(rec=False, paused=False)
        return True, 100, "", {"outputPath": "C:/Videos/2026-12-17 16-30-00.mp4"}
    elif kind in ("PauseRecord", "ResumeRecord"):
        state["paused"] = kind == "PauseRecord"
    elif kind in ("StartReplayBuffer", "StopReplayBuffer"):
        state["buffer"] = kind == "StartReplayBuffer"
    elif kind == "SaveReplayBuffer":
        if not state["buffer"]:
            return False, 501, "Not running", {}
    elif kind == "SetCurrentProgramScene":
        state["scene"] = data["sceneName"]
    elif kind != "CreateRecordChapter":
        return False, 204, "Unknown request", {}
    return ok


def serve(conn):
    try:
        request = b""
        while b"\r\n\r\n" not in request:
            request += conn.recv(4096)
        key = next(line.split(b": ", 1)[1] for line in request.split(b"\r\n") if line.lower().startswith(b"sec-websocket-key"))
        accept = base64.b64encode(hashlib.sha1(key.strip() + b"258EAFA5-E914-47DA-95CA-C5AB0DC85B11").digest())
        conn.sendall(b"HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n"
                     b"Sec-WebSocket-Protocol: obswebsocket.json\r\nSec-WebSocket-Accept: " + accept + b"\r\n\r\n")
        salt, challenge = secrets.token_hex(8), secrets.token_hex(8)
        send(conn, {"op": 0, "d": {"rpcVersion": 1, "authentication": {"salt": salt, "challenge": challenge}}})
        hello = read_message(conn)
        if hello["d"].get("authentication") != b64sha(b64sha(PASSWORD + salt) + challenge):
            log.write("WRONG PASSWORD\n")
            conn.sendall(b"\x88\x02" + struct.pack(">H", 4009))
            return
        log.write("CONNECTED\n")
        send(conn, {"op": 2, "d": {"negotiatedRpcVersion": 1}})
        while True:
            d = read_message(conn)["d"]
            ok, code, comment, data = answer(d["requestType"], d.get("requestData", {}))
            status = {"result": ok, "code": code}
            if comment:
                status["comment"] = comment
            send(conn, {"op": 7, "d": {"requestType": d["requestType"], "requestId": d["requestId"],
                                       "requestStatus": status, "responseData": data}})
    except (ConnectionError, OSError):
        log.write("DISCONNECTED\n")


threading.Timer(900, lambda: os._exit(0)).start()
while True:
    client, _ = server.accept()
    threading.Thread(target=serve, args=(client,), daemon=True).start()
