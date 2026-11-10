package vn.staynest.support;

import java.lang.reflect.*;
import java.sql.*;
import javax.sql.DataSource;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.datasource.DelegatingDataSource;

                                                                                            
@TestConfiguration(proxyBeanMethods=false)
public class JdbcTestHooks {
    public static final ThreadLocal<Runnable> AFTER_INVENTORY_UPDATE=new ThreadLocal<>();
    public static final ThreadLocal<Runnable> BEFORE_USER_INSERT=new ThreadLocal<>();
    public static final ThreadLocal<Runnable> BEFORE_BOOKING_INSERT=new ThreadLocal<>();
    public static final ThreadLocal<Runnable> AFTER_PAYMENT_HISTORY_COUNT=new ThreadLocal<>();
    public static final ThreadLocal<Runnable> AFTER_STATS_GROSS=new ThreadLocal<>();
    public static final ThreadLocal<Runnable> AFTER_AUTH_TOKEN_PROBE=new ThreadLocal<>();
    public static final ThreadLocal<Runnable> AFTER_AUTH_TOKEN_INSERT=new ThreadLocal<>();
    public static final ThreadLocal<Runnable> AFTER_AUTH_TOKEN_UPDATE=new ThreadLocal<>();
    @Bean static BeanPostProcessor reservationHooks() {
        return new BeanPostProcessor() {
            @Override public Object postProcessAfterInitialization(Object bean,String name) {
                if(!(bean instanceof DataSource datasource)) {return bean;}
                return new DelegatingDataSource(datasource) {
                    @Override public Connection getConnection() throws SQLException {return wrap(super.getConnection());}
                    @Override public Connection getConnection(String user,String password) throws SQLException {return wrap(super.getConnection(user,password));}
                };
            }
        };
    }
    static Object call(Method method,Object target,Object[] args) throws Throwable {
        try {return method.invoke(target,args);} catch(InvocationTargetException ex) {throw ex.getCause();}
    }
    static Connection wrap(Connection connection) {
        return (Connection)Proxy.newProxyInstance(Connection.class.getClassLoader(),new Class<?>[]{Connection.class},(proxy,method,args)->{
            Object result=call(method,connection,args);
            if(method.getName().equals("prepareStatement") && args[0] instanceof String sql && result instanceof PreparedStatement statement) {
                return Proxy.newProxyInstance(PreparedStatement.class.getClassLoader(),new Class<?>[]{PreparedStatement.class},(p,m,a)->{
                    boolean execute=m.getName().startsWith("execute");
                    if(execute && sql.startsWith("insert into users ")) {run(BEFORE_USER_INSERT);}
                    if(execute && sql.startsWith("insert into bookings ")) {run(BEFORE_BOOKING_INSERT);}
                    Object value=call(m,statement,a);
                    if(execute && sql.startsWith("insert into refresh_tokens ")) {run(AFTER_AUTH_TOKEN_INSERT);}
                    if(execute && sql.startsWith("update refresh_tokens ")) {run(AFTER_AUTH_TOKEN_UPDATE);}
                    if(execute && sql.startsWith("select ") && !sql.contains("for update")) {
                        if(sql.contains("from refresh_tokens ")) {run(AFTER_AUTH_TOKEN_PROBE);}
                    }
                    if(execute && sql.startsWith("update room_availability ")) {run(AFTER_INVENTORY_UPDATE);}
                    if(execute && sql.startsWith("select count(") && sql.contains("from payments ")) {run(AFTER_PAYMENT_HISTORY_COUNT);}
                    if(execute && sql.startsWith("select coalesce(sum(") && sql.contains(".amount)") && sql.contains("from payments ")) {run(AFTER_STATS_GROSS);}
                    return value;
                });
            }
            return result;
        });
    }
    static void run(ThreadLocal<Runnable> hook) {var action=hook.get();if(action!=null) {hook.remove();action.run();}}
}
