package vn.staynest.feature.search;

import java.lang.reflect.*;
import java.sql.*;
import java.util.*;
import javax.sql.DataSource;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.datasource.DelegatingDataSource;

                                                                                                         
@TestConfiguration(proxyBeanMethods=false)
class SearchSqlCapture {
    record Statement(String sql,Object[] parameters) { }
    static final ThreadLocal<List<Statement>> CAPTURE=new ThreadLocal<>();
    static final ThreadLocal<Runnable> AFTER_COUNT=new ThreadLocal<>();

    @Bean static BeanPostProcessor searchDatasourceCapture() {
        return new BeanPostProcessor() {
            @Override public Object postProcessAfterInitialization(Object bean,String name) {
                if(!(bean instanceof DataSource datasource)) { return bean; }
                return new DelegatingDataSource(datasource) {
                    @Override public Connection getConnection() throws SQLException { return connection(super.getConnection()); }
                    @Override public Connection getConnection(String user,String password) throws SQLException { return connection(super.getConnection(user,password)); }
                };
            }
        };
    }
    static Object invoke(Method method,Object target,Object[] args) throws Throwable {
        try { return method.invoke(target,args); } catch(InvocationTargetException ex) { throw ex.getCause(); }
    }
    static Connection connection(Connection delegate) {
        return (Connection)Proxy.newProxyInstance(Connection.class.getClassLoader(),new Class<?>[]{Connection.class},(proxy,method,args)->{
            Object result=invoke(method,delegate,args);
            if(method.getName().equals("prepareStatement") && args[0] instanceof String sql && result instanceof PreparedStatement statement) {
                return statement(statement,sql);
            }
            return result;
        });
    }
    static PreparedStatement statement(PreparedStatement delegate,String sql) {
        Map<Integer,Object> parameters=new TreeMap<>();
        return (PreparedStatement)Proxy.newProxyInstance(PreparedStatement.class.getClassLoader(),new Class<?>[]{PreparedStatement.class},(proxy,method,args)->{
            String name=method.getName();
            if(name.startsWith("set") && args!=null && args.length>=2 && args[0] instanceof Integer index) {
                parameters.put(index,name.equals("setNull")?null:args[1]);
            }
            if(name.equals("clearParameters")) { parameters.clear(); }
            Object result=invoke(method,delegate,args);
            if(name.equals("executeQuery") && sql.startsWith("select") && sql.contains("room_availability")) {
                if(CAPTURE.get()!=null) { CAPTURE.get().add(new Statement(sql,parameters.values().toArray())); }
                if(sql.startsWith("select count(") && AFTER_COUNT.get()!=null) {
                    Runnable action=AFTER_COUNT.get(); AFTER_COUNT.remove(); action.run();
                }
            }
            return result;
        });
    }
}
