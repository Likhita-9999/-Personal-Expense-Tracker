//Import the libraries required for networking,file handling,date and time
import java.io.IOException;
import java.net.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import com.sun.net.httpserver.*;
public class Main{
    static final Path ACCOUNT = Path.of("account.txt");    
    static final Path EXPENSES = Path.of("expenses.txt"); 
    public static void main(String[] args) throws IOException{
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 9090), 0);
        server.createContext("/", Main::dashboard);
        server.createContext("/account", Main::account);
        server.createContext("/add", Main::add);
        server.createContext("/delete", Main::delete);
        server.start();
        System.out.println("Open http://127.0.0.1:9090");
    }
    // PAGE 1: Create the account (only once). Can be opened again to change salary.
    static void account(HttpExchange x) throws IOException {
        if (x.getRequestMethod().equals("POST")) {
            String[] parts = readForm(x);                  // name, salary
            double salary = Double.parseDouble(value(parts[1]));
            Files.write(ACCOUNT, List.of(value(parts[0]), String.valueOf(salary)));
            goHome(x);
            return;
        }
        String name = "";
        String salary = "";
        if (Files.exists(ACCOUNT)) {
            List<String> account = Files.readAllLines(ACCOUNT);
            name = account.get(0);
            salary = account.get(1);
        }
        show(x, "<h2>Your account</h2><form method='post'>"
                + "<input name='name' placeholder='Your name' value='" + name + "' required>"
                + "<input name='salary' type='number' min='0' step='0.01' placeholder='Monthly salary' value='" + salary + "' required>"
                + "<button>Save</button></form>");
    }
    
    // PAGE 2: Dashboard with salary, expenses and savings
    static void dashboard(HttpExchange x) throws IOException {
        if (!Files.exists(ACCOUNT)) {                      // no account yet
            x.getResponseHeaders().set("Location", "/account");
            x.sendResponseHeaders(303, -1);
            x.close();
            return;
        }
        List<String> account = Files.readAllLines(ACCOUNT);
        double salary = Double.parseDouble(account.get(1));

        // Add up only this month's expenses
        String month = YearMonth.now().toString();         // like 2026-12
        String rows = "";
        double spent = 0;
        List<String> lines = Files.exists(EXPENSES) ? Files.readAllLines(EXPENSES) : List.of();
        for (int i = 0; i < lines.size(); i++) {
            String[] p = lines.get(i).split("\t");        // date, item, amount
            if (p[0].startsWith(month)) {
                rows += "<tr><td>" + p[0] + "</td><td>" + p[1] + "</td><td>" + money(Double.parseDouble(p[2])) + "</td>"
                        + "<td><form method='post' action='/delete'>"
                        + "<input type='hidden' name='row' value='" + i + "'><button>Delete</button></form></td></tr>";
                spent += Double.parseDouble(p[2]);
            }
        }
        double saved = salary - spent;

        String result = saved >= 0
                ? "<h3>You saved: " + money(saved) + "</h3>"
                : "<h3 style='color:red'>You overspent by: " + money(-saved) + "</h3>";

        show(x, "<h2>Hello, " + account.get(0) + "!</h2>"
                + "<p>Monthly salary: <b>" + money(salary) + "</b></p>"
                + "<p>Spent this month: <b>" + money(spent) + "</b></p>"
                + result
                + "<h2>Add expense</h2><form method='post' action='/add'>"
                + "<input name='item' placeholder='Item' required>"
                + "<input name='amount' type='number' min='0.01' step='0.01' placeholder='Amount' required>"
                + "<button>Add</button></form>"
                + "<h2>This month's expenses</h2>"
                + "<table><tr><th>Date</th><th>Item</th><th>Amount</th><th>Action</th></tr>" + rows + "</table>");
    }

    // Saves a new expense, then returns to the dashboard
    static void add(HttpExchange x) throws IOException {
        if (x.getRequestMethod().equals("POST")) {
            String[] parts = readForm(x);                  // item, amount
            double amount = Double.parseDouble(value(parts[1]));
            Files.writeString(EXPENSES, LocalDate.now() + "\t" + value(parts[0]) + "\t" + amount + "\n",
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        }
        goHome(x);
    }

    // Removes one expense
    static void delete(HttpExchange x) throws IOException {
        if (x.getRequestMethod().equals("POST")) {
            int row = Integer.parseInt(value(readForm(x)[0]));
            List<String> lines = new java.util.ArrayList<>(Files.readAllLines(EXPENSES));
            if (row >= 0 && row < lines.size()) {
                lines.remove(row);
                Files.write(EXPENSES, lines);
            }
        }
        goHome(x);
    }

    static String[] readForm(HttpExchange x) throws IOException {
        return new String(x.getRequestBody().readAllBytes()).split("&");
    }

    // Redirect, so refreshing the page does not save the same thing twice
    static void goHome(HttpExchange x) throws IOException {
        x.getResponseHeaders().set("Location", "/");
        x.sendResponseHeaders(303, -1);
        x.close();
    }

    static String money(double amount) {
        return "Rs. " + String.format("%.2f", amount);
    }

    // Reads one form value and makes it safe to display and save
    static String value(String pair) throws IOException {
        String text = URLDecoder.decode(pair.substring(pair.indexOf('=') + 1), "UTF-8");
        return text.replace("<", "&lt;").replace("'", "&#39;").replaceAll("[\t\r\n]", " ");
    }

    // Common layout: header, menu and style for every page
    static void show(HttpExchange x, String content) throws IOException {
        String page = "<!DOCTYPE html><meta name='viewport' content='width=device-width'>"
                + "<title>Expense Tracker</title><style>"
                + "body{font-family:sans-serif;max-width:600px;margin:auto;padding:16px;min-height:100vh;"
                + "background:linear-gradient(135deg,#ffecd2,#c2e9fb) fixed}"
                + "h1{text-align:center;color:#6a1b9a}h2{color:#e65100}h3{color:#2e7d32}"
                + "nav{background:linear-gradient(90deg,#6a1b9a,#e91e63);padding:14px;border-radius:12px;text-align:center}"
                + "nav a{color:white;margin:0 12px;font-weight:bold;text-decoration:none}"
                + "nav a:hover{color:#ffeb3b}"
                + ".card{background:white;margin-top:16px;padding:20px;border-radius:12px;box-shadow:0 4px 12px #0002}"
                + "input{display:block;width:100%;box-sizing:border-box;margin:10px 0;padding:10px;"
                + "border:2px solid #ab47bc;border-radius:8px}"
                + "button{background:#ff5722;color:white;border:0;border-radius:8px;padding:10px 24px;font-weight:bold}"
                + "button:hover{background:#e64a19}"
                + "table{width:100%;border-collapse:collapse}th{background:#00897b;color:white}"
                + "td,th{border:1px solid #b2dfdb;padding:10px;text-align:left}"
                + "tr:nth-child(even){background:#e0f2f1}"
                + "</style><h1>Personal Expense Tracker</h1>"
                + "<nav><a href='/'>Dashboard</a><a href='/account'>My account</a></nav>"
                + "<div class='card'>" + content + "</div>";
        byte[] bytes = page.getBytes("UTF-8");
        x.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
        x.sendResponseHeaders(200, bytes.length);
        x.getResponseBody().write(bytes);
        x.close();
    }
}
