package com.labsync.dao;


import com.labsync.service.AuthService;
import java.io.*;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import java.util.function.*;

/** JDBC helpers. All inputs use PreparedStatement, and compound writes use transactions. */
public final class Database {
  private static final Properties CONFIG = new Properties();
  static {
    Path file = Paths.get("config", "db.properties");
    if (Files.exists(file)) try (InputStream in = Files.newInputStream(file)) { CONFIG.load(in); }
    catch (IOException e) { throw new ExceptionInInitializerError(e); }
  }
  public static Connection open() throws SQLException {
    String url = env("LABSYNC_DB_URL", CONFIG.getProperty("db.url", "jdbc:mysql://localhost:3306/labsync_db"));
    String user = env("LABSYNC_DB_USER", CONFIG.getProperty("db.user", "root"));
    String pass = env("LABSYNC_DB_PASSWORD", CONFIG.getProperty("db.password", ""));
    return DriverManager.getConnection(url, user, pass);
  }
  private static String env(String name, String fallback) { String v=System.getenv(name); return v==null?fallback:v; }
  @FunctionalInterface public interface Task<T> { T run(Connection c) throws Exception; }
  public static <T> T tx(Task<T> task) throws Exception {
    try(Connection c=open()) {
      // Avoid stale snapshot reads after acquiring a class/lab/instructor lock.
      // These write transactions serialize on shared parent rows.
      c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
      c.setAutoCommit(false);
      try { T v=task.run(c); c.commit(); return v; }
      catch(Exception e){ c.rollback(); throw e; }
    }
  }
  public static PreparedStatement prep(Connection c,String sql,Object... args) throws SQLException {
    PreparedStatement p=c.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS);
    for(int i=0;i<args.length;i++) { Object a=args[i]; if(a instanceof String s && s.isBlank()) a=null; p.setObject(i+1,a); }
    return p;
  }
  public static int run(Connection c,String sql,Object... args) throws SQLException {
    try(PreparedStatement p=prep(c,sql,args)){return p.executeUpdate();}
  }
  public static long insert(Connection c,String sql,Object... args) throws SQLException {
    try(PreparedStatement p=prep(c,sql,args)){
      p.executeUpdate(); try(ResultSet k=p.getGeneratedKeys()){if(k.next()) return k.getLong(1);} return 0;
    }
  }
  public static List<Map<String,Object>> rows(Connection c,String sql,Object... args) throws SQLException {
    try(PreparedStatement p=prep(c,sql,args); ResultSet rs=p.executeQuery()) {
      List<Map<String,Object>> list=new ArrayList<>(); ResultSetMetaData md=rs.getMetaData();
      while(rs.next()) {Map<String,Object> m=new LinkedHashMap<>(); for(int i=1;i<=md.getColumnCount();i++)m.put(md.getColumnLabel(i),sqlValue(rs.getObject(i)));list.add(m);}return list;
    }
  }
  /** Normalize JDBC 4.2 temporal objects. Connector/J may return java.time types for DATETIME. */
  public static Object sqlValue(Object value) {
    if (value instanceof java.time.LocalDateTime timestamp) return Timestamp.valueOf(timestamp);
    if (value instanceof java.time.LocalDate date) return java.sql.Date.valueOf(date);
    if (value instanceof java.time.LocalTime time) return java.sql.Time.valueOf(time);
    return value;
  }
  public static Map<String,Object> one(Connection c,String sql,Object... args) throws SQLException {
    List<Map<String,Object>> list=rows(c,sql,args); return list.isEmpty()?null:list.get(0);
  }
  public static long num(Connection c,String sql,Object...args)throws SQLException{
    Map<String,Object> m=one(c,sql,args);return m==null?0:((Number)m.values().iterator().next()).longValue();
  }
  public static String str(Map<String,Object> m,String field){Object v=m==null?null:m.get(field);return v==null?"":v.toString();}
  public static long id(Map<String,Object> m,String field) {return ((Number)m.get(field)).longValue();}
  public static void check(boolean ok,String message){if(!ok)throw new IllegalArgumentException(message);}
  public static void requireRole(String... roles){
    check(AuthService.user()!=null,"You must sign in.");
    try(Connection c=open()){
      Map<String,Object> live=one(c,"SELECT u.is_active,r.role_code FROM user_accounts u JOIN roles r ON r.role_id=u.role_id WHERE u.user_id=?",AuthService.uid());
      check(live!=null&&AuthService.active(live.get("is_active")),"Your account is disabled. Sign out.");
      check(AuthService.role().equals(str(live,"role_code")),"Account role changed. Sign out and sign in again.");
    }catch(SQLException e){throw new IllegalStateException("Cannot verify account permissions: "+e.getMessage(),e);}
    boolean match=false;for(String role:roles)if(AuthService.role().equals(role))match=true;
    check(match,"Access denied for role: "+AuthService.role());
  }
}
