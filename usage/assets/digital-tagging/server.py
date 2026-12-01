from flask import Flask, request, send_file
import qrcode
import io

app = Flask(__name__)

@app.route('/generate-tag', methods=['POST'])
def generate_tag():
    batch_id = request.json.get('batchId', '')
    img = qrcode.make(batch_id)
    buf = io.BytesIO()
    img.save(buf, format='PNG')
    buf.seek(0)
    return send_file(buf, mimetype='image/png')

if __name__ == '__main__':
    app.run(host='0.0.0.0', port=5001)