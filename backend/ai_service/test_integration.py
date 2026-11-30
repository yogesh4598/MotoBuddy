import requests
import json
import time

BASE_URL = "http://127.0.0.1/motobuddy_api/api/v1"

def test_integration():
    print("--- MotoBuddy End-to-End Integration Test ---")

    # 1. Register User to get Token
    print("\n1. Registering test user...")
    reg_data = {
        "name": "Integration Tester",
        "email": f"tester_{int(time.time())}@motobuddy.com",
        "password": "Password123!"
    }
    reg_res = requests.post(f"{BASE_URL}/auth/register.php", json=reg_data)
    if reg_res.status_code != 200:
        print(f"Failed to register: {reg_res.text}")
        return

    token = reg_res.json()['data']['token']
    print(f"Got Token: {token[:15]}...")
    headers = {"Authorization": f"Bearer {token}"}

    # 2. Create Mechanic Session
    print("\n2. Creating Mechanic Session...")
    sess_data = {"title": "Automated Diagnostic"}
    sess_res = requests.post(f"{BASE_URL}/mechanic/sessions.php", json=sess_data, headers=headers)
    if sess_res.status_code != 200:
        print(f"Failed to create session: {sess_res.text}")
        return

    session_id = sess_res.json()['data']['id']
    print(f"Created Session ID: {session_id}")

    # 3. Send Chat Message (Python API must be running!)
    print("\n3. Sending Chat Message (via PHP to Python)...")
    chat_data = {
        "message": "engine is getting really hot and smells like coolant",
        "motorcycleModel": "KTM Duke 390",
        "sessionId": session_id
    }
    chat_res = requests.post(f"{BASE_URL}/mechanic/chat.php", json=chat_data, headers=headers)
    if chat_res.status_code != 200:
        print(f"Chat failed: {chat_res.text}")
        return

    chat_json = chat_res.json()
    print(f"Chat Response: {json.dumps(chat_json, indent=2)}")

    # 4. Verify Messages in Database
    print("\n4. Verifying Messages via API...")
    msg_res = requests.get(f"{BASE_URL}/mechanic/messages.php?session_id={session_id}", headers=headers)
    msg_json = msg_res.json()
    print(f"Saved Messages ({len(msg_json['data'])}):")
    for msg in msg_json['data']:
        print(f"  [{msg['senderRole']}] {msg['content'][:60]}...")

    print("\n--- Integration Test Completed Successfully ---")

if __name__ == "__main__":
    test_integration()
