package com.example.flopbox.utils;

import java.lang.reflect.Field;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import jakarta.ws.rs.core.Response;

public class Utils {
	
	
	public static Response getFieldError(List<String> fieldnames) {
		return Response.status(Response.Status.BAD_REQUEST)
				.entity("Field ERROR : " + fieldnames.toString())
				.build();
	}
	
	public static List<String> getFieldsNull(Object object) throws IllegalAccessException {
		Field[] fields = object.getClass().getDeclaredFields();
		List<String> fieldsName = new ArrayList<>();
		for (Field f : fields) {
			f.setAccessible(true);
			Object value = f.get(object);
			if (value == null) {
				fieldsName.add(f.getName());
			}
		}
		return fieldsName;
	}
	
	public static void setUpPreparedStatment(PreparedStatement pstmt, Object[] params) throws SQLException {
		for (int i = 0; i < params.length; i++) {
            if (params[i] instanceof String) {
                pstmt.setString(i + 1, (String) params[i]);
            } else if (params[i] instanceof Integer) {
                pstmt.setInt(i + 1, (Integer) params[i]);
            }
        }
	}
}
