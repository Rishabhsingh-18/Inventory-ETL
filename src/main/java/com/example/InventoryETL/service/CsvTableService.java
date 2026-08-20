package com.example.InventoryETL.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

import java.math.BigDecimal;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

import java.util.HashSet;
import java.util.Set;

@Service
public class CsvTableService {

    private final JdbcTemplate jdbcTemplate;

    public CsvTableService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }


    private final Set<String> inventoryIds = new HashSet<>();

    
    private String normalizeDate(String value) {

        if (value == null || value.trim().isEmpty()) {
            return null;
        }

        value = value.trim();

        String[] patterns = {
        "yyyy-MM-dd",
        "dd/MM/yyyy",
        "MM-dd-yyyy",
        "yyyy/MM/dd",
        "dd-MMM-yyyy",
        "MMM dd, yyyy",
        "dd-MM-yyyy",
        "MM/dd/yyyy",
        "dd.MM.yyyy",
        "yyyy.MM.dd"
};

        for (String pattern : patterns) {

            try {

                DateTimeFormatter formatter =
                        DateTimeFormatter.ofPattern(pattern);

                LocalDate date =
                        LocalDate.parse(value, formatter);

                return date.toString();

            } catch (DateTimeParseException e) {

                // try next format

            }
        }

        return null;
    }

    
    private Object cleanValue(String column, String value) {

        if (value == null || value.trim().isEmpty()) {
            return null;
        }

        value = value.trim();

        try {

            if(column.equalsIgnoreCase("Quantity")
        || column.equalsIgnoreCase("Qty")
        || column.equalsIgnoreCase("Stock")) {

                int qty = Integer.parseInt(value);

                if (qty < 0) {
                    qty = 0;
                }

                return qty;
            }

          if(column.equalsIgnoreCase("UnitPrice")
        || column.equalsIgnoreCase("Price")
        || column.equalsIgnoreCase("Cost")
        || column.equalsIgnoreCase("Amount")) {

                BigDecimal price = new BigDecimal(value);

                if (price.compareTo(BigDecimal.ZERO) < 0) {
                    price = BigDecimal.ZERO;
                }

                return price;
            }

            if (column.toLowerCase().contains("date")) {
    return normalizeDate(value);
}

            return value;

        } catch (Exception e) {

            return null;
        }

    }

    public String createTableFromCSV(MultipartFile file) throws IOException {

        try (BufferedReader reader =
                     new BufferedReader(
                             new InputStreamReader(file.getInputStream()))) {

            String header = reader.readLine();

            if (header == null || header.trim().isEmpty()) {
                throw new RuntimeException("CSV file is empty!");
            }

            String[] columns = header.split(",");

            String tableName = file.getOriginalFilename()
                    .replaceAll("(?i)\\.csv$", "")
                    .replaceAll("[^a-zA-Z0-9]", "_")
                    .replaceAll("_+", "_")
                    .replaceAll("^_|_$", "")
                    .toLowerCase();
                                
            inventoryIds.clear();

            
            jdbcTemplate.execute("DROP TABLE IF EXISTS `" + tableName + "`");

            

            StringBuilder createSql = new StringBuilder();

            createSql.append("CREATE TABLE `")
                    .append(tableName)
                    .append("` (");

            for (String column : columns) {

                column = column.trim()
                        .replaceAll("[^a-zA-Z0-9]", "_")
                        .replaceAll("_+", "_")
                        .replaceAll("^_|_$", "");

                String dataType = "VARCHAR(255)";

                if (column.equalsIgnoreCase("Quantity")
        || column.equalsIgnoreCase("Qty")
        || column.equalsIgnoreCase("Stock")) {

    dataType = "INT";

} else if (column.equalsIgnoreCase("UnitPrice")
        || column.equalsIgnoreCase("Price")
        || column.equalsIgnoreCase("Cost")
        || column.equalsIgnoreCase("Amount")) {

    dataType = "DECIMAL(10,2)";
} else if (column.toLowerCase().contains("date")) {

    dataType = "DATE";
}

                createSql.append("`")
                        .append(column)
                        .append("` ")
                        .append(dataType)
                        .append(",");

            }

            createSql.deleteCharAt(createSql.length() - 1);

            createSql.append(")");

            System.out.println(createSql);

            jdbcTemplate.execute(createSql.toString());

            StringBuilder insertSql = new StringBuilder();

            insertSql.append("INSERT INTO `")
                    .append(tableName)
                    .append("` VALUES(");

            for (int i = 0; i < columns.length; i++) {

                insertSql.append("?");

                if (i < columns.length - 1) {

                    insertSql.append(",");

                }

            }

            insertSql.append(")");

            

            String line;

            int inserted = 0;

            while ((line = reader.readLine()) != null) {

                if (line.trim().isEmpty()) {

                    continue;

                }

                String[] values = line.split(",", -1);

                Object[] params = new Object[columns.length];

                String inventoryId = null;

                for (int i = 0; i < columns.length; i++) {

                    String columnName = columns[i].trim();

                    String value = i < values.length ? values[i] : "";

                    Object cleaned = cleanValue(columnName, value);

                    params[i] = cleaned;

                    if (columnName.equalsIgnoreCase("InventoryID")) {

                        if (cleaned != null) {

                            inventoryId = cleaned.toString();

                        }

                    }

                }

              

                if (inventoryId != null) {

                    if (inventoryIds.contains(inventoryId)) {

                        System.out.println("Duplicate skipped : " + inventoryId);

                        continue;

                    }

                    inventoryIds.add(inventoryId);

                }

                jdbcTemplate.update(insertSql.toString(), params);

                inserted++;

            }

            System.out.println("--------------------------------");

            System.out.println("Table Created : " + tableName);

            System.out.println("Rows Inserted : " + inserted);

            System.out.println("--------------------------------");

            return tableName;

        }

    }

}