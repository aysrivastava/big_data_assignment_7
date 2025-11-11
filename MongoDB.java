import static com.mongodb.client.model.Filters.*;
import static com.mongodb.client.model.Projections.*;
import static com.mongodb.client.model.Aggregates.*;

import java.io.BufferedReader;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.bson.Document;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoCursor;
import com.mongodb.client.MongoDatabase;

public class MongoDB {
    public static final String DATABASE_NAME = "mydb";
    public MongoClient mongoClient;
    public MongoDatabase db;

    public static void main(String[] args) throws Exception {
        MongoDB qmongo = new MongoDB();
        qmongo.connect();
        
        // Test with actual IDs that exist in the data
        System.out.println("=== Testing Query 1: Customer name for custkey=1 ===");
        System.out.println(qmongo.query1(1));
        
        System.out.println("\n=== Testing Query 2: Order date for orderkey=1 ===");
        System.out.println(qmongo.query2(1));
        
        System.out.println("\n=== Testing Query 2Nest: Order date for orderkey=1 (nested) ===");
        System.out.println(qmongo.query2Nest(1));
        
        System.out.println("\n=== Testing Query 3: Total orders count ===");
        System.out.println(qmongo.query3());
        
        System.out.println("\n=== Testing Query 3Nest: Total orders count (nested) ===");
        System.out.println(qmongo.query3Nest());
        
        System.out.println("\n=== Testing Query 4: Top 5 customers by order amount ===");
        System.out.println(toString(qmongo.query4()));
        
        System.out.println("\n=== Testing Query 4Nest: Top 5 customers by order amount (nested) ===");
        System.out.println(toString(qmongo.query4Nest()));
        
        qmongo.mongoClient.close();
    }

    public MongoDatabase connect() {
        try {
            String url = "mongodb+srv://g24ai2036_ayush:g24ai2036@cluster0.britc0k.mongodb.net/?retryWrites=true&w=majority";
            mongoClient = MongoClients.create(url);
        } catch (Exception ex) {
            System.out.println("Exception: " + ex);
            ex.printStackTrace();
        }

        db = mongoClient.getDatabase(DATABASE_NAME);
        System.out.println("Connected to database: " + DATABASE_NAME);
        return db;
    }

    public void load() throws Exception {
        loadCustomerData();
        loadOrdersData();
    }

    private void loadCustomerData() throws Exception {
        MongoCollection<Document> customerCol = db.getCollection("customer");
        customerCol.drop();
        
        String filePath = "data/customer.tbl";
        List<Document> customers = new ArrayList<>();
        
        try (BufferedReader br = new BufferedReader(new FileReader(filePath))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] fields = line.split("\\|");
                Document customer = new Document()
                    .append("custkey", Integer.parseInt(fields[0]))
                    .append("name", fields[1])
                    .append("address", fields[2])
                    .append("nationkey", Integer.parseInt(fields[3]))
                    .append("phone", fields[4])
                    .append("acctbal", Double.parseDouble(fields[5]))
                    .append("mktsegment", fields[6])
                    .append("comment", fields[7]);
                customers.add(customer);
                
                if (customers.size() >= 1000) {
                    customerCol.insertMany(customers);
                    customers.clear();
                }
            }
            
            if (!customers.isEmpty()) {
                customerCol.insertMany(customers);
            }
        }
        System.out.println("Loaded customer data: " + customerCol.countDocuments() + " records");
    }

    private void loadOrdersData() throws Exception {
        MongoCollection<Document> ordersCol = db.getCollection("orders");
        ordersCol.drop();
        
        String filePath = "data/order.tbl";
        List<Document> orders = new ArrayList<>();
        
        try (BufferedReader br = new BufferedReader(new FileReader(filePath))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] fields = line.split("\\|");
                Document order = new Document()
                    .append("orderkey", Integer.parseInt(fields[0]))
                    .append("custkey", Integer.parseInt(fields[1]))
                    .append("orderstatus", fields[2])
                    .append("totalprice", Double.parseDouble(fields[3]))
                    .append("orderdate", fields[4])
                    .append("orderpriority", fields[5])
                    .append("clerk", fields[6])
                    .append("shippriority", Integer.parseInt(fields[7]))
                    .append("comment", fields[8]);
                orders.add(order);
                
                if (orders.size() >= 1000) {
                    ordersCol.insertMany(orders);
                    orders.clear();
                }
            }
            
            if (!orders.isEmpty()) {
                ordersCol.insertMany(orders);
            }
        }
        System.out.println("Loaded orders data: " + ordersCol.countDocuments() + " records");
    }

    public void loadNest() throws Exception {
        MongoCollection<Document> custOrdersCol = db.getCollection("custorders");
        custOrdersCol.drop();
        
        Map<Integer, Document> customerMap = new HashMap<>();
        
        loadCustomersIntoMap(customerMap);
        addOrdersToCustomers(customerMap);
        
        List<Document> customerList = new ArrayList<>(customerMap.values());
        
        for (int i = 0; i < customerList.size(); i += 1000) {
            int end = Math.min(i + 1000, customerList.size());
            List<Document> batch = customerList.subList(i, end);
            custOrdersCol.insertMany(batch);
        }
        
        System.out.println("Loaded nested data: " + custOrdersCol.countDocuments() + " records");
    }

    private void loadCustomersIntoMap(Map<Integer, Document> customerMap) throws Exception {
        String filePath = "data/customer.tbl";
        
        try (BufferedReader br = new BufferedReader(new FileReader(filePath))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] fields = line.split("\\|");
                Document customer = new Document()
                    .append("custkey", Integer.parseInt(fields[0]))
                    .append("name", fields[1])
                    .append("address", fields[2])
                    .append("nationkey", Integer.parseInt(fields[3]))
                    .append("phone", fields[4])
                    .append("acctbal", Double.parseDouble(fields[5]))
                    .append("mktsegment", fields[6])
                    .append("comment", fields[7])
                    .append("orders", new ArrayList<Document>());
                customerMap.put(Integer.parseInt(fields[0]), customer);
            }
        }
    }

    private void addOrdersToCustomers(Map<Integer, Document> customerMap) throws Exception {
        String filePath = "data/order.tbl";
        
        try (BufferedReader br = new BufferedReader(new FileReader(filePath))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] fields = line.split("\\|");
                int custkey = Integer.parseInt(fields[1]);
                
                Document order = new Document()
                    .append("orderkey", Integer.parseInt(fields[0]))
                    .append("orderstatus", fields[2])
                    .append("totalprice", Double.parseDouble(fields[3]))
                    .append("orderdate", fields[4])
                    .append("orderpriority", fields[5])
                    .append("clerk", fields[6])
                    .append("shippriority", Integer.parseInt(fields[7]))
                    .append("comment", fields[8]);
                
                Document customer = customerMap.get(custkey);
                if (customer != null) {
                    List<Document> orders = (List<Document>) customer.get("orders");
                    orders.add(order);
                }
            }
        }
    }

    public String query1(int custkey) {
        System.out.println("Finding customer name for custkey: " + custkey);
        MongoCollection<Document> col = db.getCollection("customer");
        Document customer = col.find(eq("custkey", custkey)).first();
        if (customer != null) {
            return "Customer Name: " + customer.getString("name");
        }
        return "Customer not found for custkey: " + custkey;
    }

    public String query2(int orderId) {
        System.out.println("Finding order date for orderkey: " + orderId);
        MongoCollection<Document> col = db.getCollection("orders");
        Document order = col.find(eq("orderkey", orderId)).first();
        if (order != null) {
            return "Order Date: " + order.getString("orderdate");
        }
        return "Order not found for orderkey: " + orderId;
    }

    public String query2Nest(int orderId) {
        System.out.println("Finding order date for orderkey: " + orderId + " (nested collection)");
        MongoCollection<Document> col = db.getCollection("custorders");
        
        Document result = col.aggregate(Arrays.asList(
            unwind("$orders"),
            match(eq("orders.orderkey", orderId)),
            project(fields(include("orders.orderdate"), excludeId()))
        )).first();
        
        if (result != null && result.containsKey("orders")) {
            Document orders = (Document) result.get("orders");
            return "Order Date: " + orders.getString("orderdate");
        }
        return "Order not found for orderkey: " + orderId;
    }

    public long query3() {
        System.out.println("Counting total orders in orders collection");
        MongoCollection<Document> col = db.getCollection("orders");
        long count = col.countDocuments();
        return count;
    }

    public long query3Nest() {
        System.out.println("Counting total orders in custorders collection");
        MongoCollection<Document> col = db.getCollection("custorders");
        
        Document result = col.aggregate(Arrays.asList(
            unwind("$orders"),
            group(new Document("_id", null).append("totalOrders", new Document("$sum", 1)))
        )).first();
        
        if (result != null) {
            return result.getLong("totalOrders");
        }
        return 0;
    }

    public MongoCursor<Document> query4() {
        System.out.println("Finding top 5 customers by total order amount");
        MongoCollection<Document> ordersCol = db.getCollection("orders");
        
        return ordersCol.aggregate(Arrays.asList(
            group(new Document("_id", "$custkey").append("totalAmount", new Document("$sum", "$totalprice"))),
            sort(new Document("totalAmount", -1)),
            limit(5),
            lookup("customer", "_id", "custkey", "customerInfo"),
            unwind("$customerInfo"),
            project(fields(
                include("totalAmount"),
                include("customerInfo.name")
            ))
        )).iterator();
    }

    public MongoCursor<Document> query4Nest() {
        System.out.println("Finding top 5 customers by total order amount (nested)");
        MongoCollection<Document> col = db.getCollection("custorders");
        
        return col.aggregate(Arrays.asList(
            project(fields(
                include("name"),
                include("orders.totalprice")
            )),
            unwind("$orders"),
            group(new Document("_id", "$name").append("totalAmount", new Document("$sum", "$orders.totalprice"))),
            sort(new Document("totalAmount", -1)),
            limit(5),
            project(fields(
                include("_id", "totalAmount")
            ))
        )).iterator();
    }

    public MongoDatabase getDb() {
        return db;
    }

    public static String toString(MongoCursor<Document> cursor) {
        StringBuilder buf = new StringBuilder();
        int count = 0;
        buf.append("Results:\n");
        if (cursor != null) {
            while (cursor.hasNext()) {
                Document obj = cursor.next();
                buf.append(obj.toJson());
                buf.append("\n");
                count++;
            }
            cursor.close();
        }
        buf.append("Total rows: " + count);
        return buf.toString();
    }
}