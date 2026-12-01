from flask import Flask, request, jsonify, url_for
import uuid
import datetime

app = Flask(__name__)

# In-memory data storage with initial data

batches = {
    "123": {
        'id': "123",
        'batchNo': "batch-1",
        'materials': [
            {
                'id': 'mat1',
                'name': 'flour',
                'type': 'grain',
                'batchNo': 'flour-batch-1',
                'unit': 'kilogram',
                'amountCurrent': 9.5,
                'amountOriginal': 10.0,
                'arrival': '2023-04-02T12:00:00'
            },
            {
                'id': 'mat2',
                'name': 'tomato',
                'type': 'vegetable',
                'batchNo': 'tomato-batch-1',
                'unit': 'liter',
                'amountCurrent': 0.3,
                'amountOriginal': 5,
                'arrival': '2023-03-20T12:00:00'
            }
        ]
    }
}

@app.route('/batch', methods=['POST'])
def create_batch():
    data = request.json
    batch_id = str(uuid.uuid4())
    batch = {
        'id': batch_id,
        'batchNo': data['batchNo'],
        'materials': []
    }
    batches[batch_id] = batch
    response = jsonify(batch)
    response.headers['Location'] = url_for('get_batch', id=batch_id)
    return response, 201

@app.route('/batch', methods=['GET'])
def get_batches():
    return jsonify(list(batches.values()))

@app.route('/batch/<id>', methods=['GET'])
def get_batch(id):
    batch = batches.get(id)
    if not batch:
        return jsonify({'error': 'Batch not found'}), 404
    return jsonify(batch)

@app.route('/batch/<id>/materials', methods=['POST'])
def add_materials(id):
    if id not in batches:
        return jsonify({'error': 'Batch not found'}), 404
    data = request.json
    material = {
        'id': data['id'],
        'name': data['name'],
        'type': data['type'],
        'batchNo': data['batchNo'],
        'unit': data['unit'],
        'amountCurrent': data['amountCurrent'],
        'amountOriginal': data['amountOriginal'],
        'arrival': data['arrival']
    }
    batches[id]['materials'].append(material)
    return '', 204

@app.route('/batch/<id>/materials', methods=['GET'])
def get_materials(id):
    if id not in batches:
        return jsonify({'error': 'Batch not found'}), 404
    return jsonify(batches[id]['materials'])

if __name__ == '__main__':
    app.run(host='0.0.0.0', port=5001, debug=True)