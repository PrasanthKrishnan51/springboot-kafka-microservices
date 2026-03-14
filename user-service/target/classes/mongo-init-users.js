// MongoDB init script for ecommerce_users database
db = db.getSiblingDB('ecommerce_users');

// Create application user with least-privilege access
db.createUser({
  user: 'user_service',
  pwd: 'user_service_pass',
  roles: [{ role: 'readWrite', db: 'ecommerce_users' }]
});

// Create collections with validators
db.createCollection('users', {
  validator: {
    $jsonSchema: {
      bsonType: 'object',
      required: ['username', 'email', 'password', 'roles'],
      properties: {
        username: { bsonType: 'string', minLength: 3, maxLength: 50 },
        email:    { bsonType: 'string' },
        password: { bsonType: 'string' },
        roles:    { bsonType: 'array' },
        enabled:  { bsonType: 'bool' }
      }
    }
  }
});

// Indexes for performance
db.users.createIndex({ username: 1 }, { unique: true });
db.users.createIndex({ email: 1 },    { unique: true });
db.users.createIndex({ createdAt: 1 });

print('✅ ecommerce_users database initialized');
