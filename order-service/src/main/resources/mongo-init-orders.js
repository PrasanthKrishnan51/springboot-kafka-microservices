// MongoDB init script for ecommerce_orders database
db = db.getSiblingDB('ecommerce_orders');

db.createUser({
  user: 'order_service',
  pwd: 'order_service_pass',
  roles: [{ role: 'readWrite', db: 'ecommerce_orders' }]
});

db.createCollection('orders', {
  validator: {
    $jsonSchema: {
      bsonType: 'object',
      required: ['userId', 'orderNumber', 'status', 'items', 'totalAmount'],
      properties: {
        userId:      { bsonType: 'string' },
        orderNumber: { bsonType: 'string' },
        status:      { bsonType: 'string' },
        items:       { bsonType: 'array', minItems: 1 },
        totalAmount: { bsonType: 'decimal' }
      }
    }
  }
});

// Indexes
db.orders.createIndex({ userId: 1 });
db.orders.createIndex({ orderNumber: 1 }, { unique: true });
db.orders.createIndex({ status: 1 });
db.orders.createIndex({ createdAt: -1 });
db.orders.createIndex({ userId: 1, status: 1 });

print('✅ ecommerce_orders database initialized');
