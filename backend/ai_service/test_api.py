import requests

url = 'http://127.0.0.1:8000/predict'
data = {
    "message": "my bike is clicking when i try to start it",
    "motorcycleModel": "Himalayan 411"
}

try:
    response = requests.post(url, json=data)
    print("Status Code:", response.status_code)
    print("Response Body:", response.json())
except Exception as e:
    print("Error:", e)
