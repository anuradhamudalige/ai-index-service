package com.ymss.ap.application.files.util;

import com.ymss.ap.application.files.model.ReferencedObject;
import com.ymss.ap.application.files.model.SqlStatementInfo;
import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.ExpressionVisitorAdapter;
import net.sf.jsqlparser.expression.Function;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.schema.Column;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.Statements;
import net.sf.jsqlparser.statement.create.table.CreateTable;
import net.sf.jsqlparser.statement.create.view.CreateView;
import net.sf.jsqlparser.statement.delete.Delete;
import net.sf.jsqlparser.statement.insert.Insert;
import net.sf.jsqlparser.statement.select.Join;
import net.sf.jsqlparser.statement.select.PlainSelect;
import net.sf.jsqlparser.statement.select.Select;
import net.sf.jsqlparser.statement.select.SelectItem;
import net.sf.jsqlparser.statement.update.Update;
import net.sf.jsqlparser.util.TablesNamesFinder;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@UtilityClass
public class SqlParserUtility {
  /**
   * Extract all referenced objects (tables, views, functions) and columns from a SELECT statement.
   */
  private void extractFromSelect(Select select, Set<ReferencedObject> referencedObjects,
                                 Set<String> allColumns, Set<String> referencedColumns, Set<String> schemas) {
    if (select.getSelectBody() instanceof PlainSelect plainSelect) {
      // Extract tables/views referenced in FROM clause (use safe wrapper)
      Set<String> tablesInSelect = safeGetTables((Statement) select);
      for (String table : tablesInSelect) {
        referencedObjects.add(ReferencedObject.builder().name(table).type("TABLE_OR_VIEW").build());
        // try to capture schema from fully qualified table name (schema.table)
        String schema = extractSchemaFromQualifiedName(table);
        if (schema != null) schemas.add(schema);
      }

      // Extract columns and functions from SELECT items
      for (SelectItem item : plainSelect.getSelectItems()) {
        if (item instanceof Expression expr) {
          expr.accept(new ExpressionVisitorAdapter() {
            @Override
            public void visit(Column column) {
              allColumns.add(column.getFullyQualifiedName());
            }

            @Override
            public void visit(net.sf.jsqlparser.expression.Function function) {
              referencedObjects.add(ReferencedObject.builder().name(function.getName()).type("FUNCTION").build());
            }
          });
        }
      }

      // Extract referenced columns and functions from WHERE
      Expression where = plainSelect.getWhere();
      if (where != null) {
        where.accept(new ExpressionVisitorAdapter() {
          @Override
          public void visit(Column column) {
            // Get fully qualified name (includes table/alias prefix if available)
            String columnName = column.getFullyQualifiedName();
            if (columnName != null && !columnName.isEmpty()) {
              referencedColumns.add(columnName);
              // try to infer schema from column if it contains a dot (schema.table.column or table.column)
              String maybeSchema = extractSchemaFromQualifiedName(columnName);
              if (maybeSchema != null) schemas.add(maybeSchema);
            } else if (column.getColumnName() != null) {
              referencedColumns.add(column.getColumnName());
            }
          }

          @Override
          public void visit(net.sf.jsqlparser.expression.Function function) {
            referencedObjects.add(ReferencedObject.builder().name(function.getName()).type("FUNCTION").build());
          }
        });
      }

      // Extract referenced columns and functions from JOIN ON
      if (plainSelect.getJoins() != null) {
        for (Join join : plainSelect.getJoins()) {
          Expression onExpr = join.getOnExpression();
          if (onExpr != null) {
            onExpr.accept(new ExpressionVisitorAdapter() {
              @Override
              public void visit(Column column) {
                // Get fully qualified name (includes table/alias prefix if available)
                String columnName = column.getFullyQualifiedName();
                if (columnName != null && !columnName.isEmpty()) {
                  referencedColumns.add(columnName);
                  String maybeSchema = extractSchemaFromQualifiedName(columnName);
                  if (maybeSchema != null) schemas.add(maybeSchema);
                } else if (column.getColumnName() != null) {
                  referencedColumns.add(column.getColumnName());
                }
              }

              @Override
              public void visit(net.sf.jsqlparser.expression.Function function) {
                referencedObjects.add(ReferencedObject.builder().name(function.getName()).type("FUNCTION").build());
              }
            });
          }
        }
      }
    }
  }

  /**
   * Extract dependencies from an expression (columns, functions, tables, etc.)
   * This is used to extract dependencies from WHERE clauses, function bodies, and other expressions
   */
  private void extractDependencies(Expression expression, Set<ReferencedObject> referencedObjects,
                                   Set<String> columns) {
    if (expression != null) {
      expression.accept(new ExpressionVisitorAdapter() {
        @Override
        public void visit(Column column) {
          // Get fully qualified column name
          String columnName = column.getFullyQualifiedName();
          if (columnName != null && !columnName.isEmpty()) {
            columns.add(columnName);
          } else if (column.getColumnName() != null) {
            columns.add(column.getColumnName());
          }
        }

        @Override
        public void visit(Function function) {
          // Extract function calls and nested dependencies
          referencedObjects.add(ReferencedObject.builder()
            .name(function.getName())
            .type("FUNCTION")
            .build());

          // Also extract parameters/expressions from the function
          if (function.getParameters() != null) {
            function.getParameters().getExpressions().forEach(expr ->
              extractDependencies(expr, referencedObjects, columns)
            );
          }
        }
      });
    }
  }

  // Helper to extract schema from a qualified name like schema.table or schema.table.column
  private String extractSchemaFromQualifiedName(String qualifiedName) {
    if (qualifiedName == null) return null;
    // normalize and split on dots, ignore quoted identifiers
    String name = qualifiedName.trim();
    if (name.contains(".")) {
      String[] parts = name.split("\\.");
      if (parts.length >= 2) {
        return parts[0];
      }
    }
    return null;
  }

  // Simple regex-based table extractor used as a fallback when TablesNamesFinder cannot handle a statement type
  private Set<String> extractTablesByRegex(String sql) {
    Set<String> found = new HashSet<>();
    if (sql == null || sql.trim().isEmpty()) return found;
    // Match FROM <identifier> and JOIN <identifier> (case-insensitive). Capture identifiers like schema.table or table
    // Use a negated class to avoid issues with quoted identifiers and complex punctuation
    Pattern p = Pattern.compile("(?i)\\b(from|join)\\b\\s+([^\\s,;()]+)");
    Matcher m = p.matcher(sql);
    while (m.find()) {
      String ident = m.group(2);
      if (ident != null) {
        // strip trailing commas or parentheses
        ident = ident.replaceAll("[,;()]+$", "").trim();
        // if alias follows (e.g., table t), keep only the first token before whitespace
        String[] parts = ident.split("\\s+");
        if (parts.length > 0) ident = parts[0];
        // remove surrounding quotes if present
        if ((ident.startsWith("\"") && ident.endsWith("\"")) || (ident.startsWith("'") && ident.endsWith("'"))) {
          ident = ident.substring(1, ident.length() - 1);
        }
        found.add(ident);
      }
    }
    return found;
  }

  // Clean SQL content by removing SQL*Plus / environment directives that the parser doesn't understand
  private String cleanSqlContent(String sqlContent) {
    if (sqlContent == null) return null;
    StringBuilder sb = new StringBuilder();
    String[] lines = sqlContent.split("\\r?\\n");
    for (String l : lines) {
      if (l == null) continue;
      String t = l.trim();
      if (t.isEmpty()) continue;
      String u = t.toUpperCase();
      if (u.startsWith("SET ") || u.startsWith("PROMPT ") || u.startsWith("DEFINE ") || u.equals("/")
        || u.startsWith("INSERT INTO ") || u.startsWith("-- ") || u.startsWith("VALUES (")) {
        // skip
        continue;
      }
      sb.append(l).append(System.lineSeparator());
    }
    return sb.toString();
  }

  // Robustly parse statements: try parsing the whole content, on failure split by semicolon and parse each statement
  private List<Statement> parseStatementsRobust(String sqlContent) {
    List<Statement> result = new ArrayList<>();
    if (sqlContent == null || sqlContent.trim().isEmpty()) return result;
    try {
      Statements stmts = CCJSqlParserUtil.parseStatements(sqlContent);
      if (stmts != null && stmts.getStatements() != null) {
        result.addAll(stmts.getStatements());
        return result;
      }
    } catch (Exception e) {
      log.debug("parseStatementsRobust: full-parse failed, falling back to per-statement parsing: {}", e.getMessage());
      // fallback below
    }

    // Fallback: split by semicolon and try to parse each non-empty part
    String[] parts = sqlContent.split(";");
    for (String part : parts) {
      String stmt = part.trim();
      if (stmt.isEmpty()) continue;
      try {
        // CCJSqlParserUtil.parse expects a single statement
        Statement single = CCJSqlParserUtil.parse(stmt + ";");
        if (single != null) result.add(single);
      } catch (Exception e) {
        log.debug("parseStatementsRobust: skipping unparsable statement fragment: {}", stmt);
      }
    }

    return result;
  }

  // Safe wrapper around TablesNamesFinder.getTables to avoid UnsupportedOperationException for certain statement types
  private Set<String> safeGetTables(Statement stmt) {
    Set<String> tables = new HashSet<>();
    if (stmt == null) return tables;
    try {
      // TablesNamesFinder can throw UnsupportedOperationException for some statement types (e.g., CreateProcedure)
      @SuppressWarnings({"rawtypes", "unchecked"})
      TablesNamesFinder tablesNamesFinder = new TablesNamesFinder();
      try {
        Set<String> found = tablesNamesFinder.getTables(stmt);
        if (found != null) tables.addAll(found);
      } catch (UnsupportedOperationException uex) {
        log.debug("safeGetTables: TablesNamesFinder unsupported for this statement type: {}", uex.getMessage());
        // fall through to regex fallback
        throw uex;
      }
    } catch (Exception e) {
      log.debug("safeGetTables: TablesNamesFinder failed ({}). Falling back to regex extraction.", e.getMessage());
      try {
        tables.addAll(extractTablesByRegex(stmt.toString()));
      } catch (Exception ex) {
        log.debug("safeGetTables: regex fallback failed: {}", ex.getMessage());
      }
    }
    return tables;
  }

  // Try to extract tables from the full SQL content for a named entity (procedure/function/trigger). This
  // scans for 'CREATE ... PROCEDURE' or 'CREATE ... FUNCTION' blocks up to the matching 'END;' and runs
  // the regex-based extractor over the block. This helps capture tables referenced inside PL/SQL bodies which
  // the parser may not expose as part of the Statement.toString().
  private Set<String> extractTablesFromEntityBody(String fullSqlContent, String entityName, String keyword) {
    Set<String> found = new HashSet<>();
    if (fullSqlContent == null || entityName == null || entityName.isEmpty()) return found;
    try {
      // Match blocks like: CREATE [OR REPLACE] PROCEDURE ... END; (case-insensitive, dotall)
      Pattern p = Pattern.compile("(?is)create\\s+(or\\s+replace\\s+)?" + keyword + "\\b[\\s\\S]*end\\s*;");
      Matcher m = p.matcher(fullSqlContent);
      while (m.find()) {
        String block = m.group();
        if (block.toUpperCase().contains(entityName.toUpperCase())) {
          found.addAll(extractTablesByRegex(block));
          log.debug("extractTablesFromEntityBody entity={} initialFound={}", entityName, found);
          // Also try to capture 'FROM <table> <alias>' and 'JOIN <table> <alias>' patterns explicitly
          try {
            Pattern fromAlias = Pattern.compile("(?i)\\b(from|join)\\b\\s+([A-Za-z_][A-Za-z0-9_\\.$\"]*)(?:\\s+([A-Za-z_][A-Za-z0-9_]*))?");
            Matcher fa = fromAlias.matcher(block);
            java.util.Map<String, String> aliasToTable = new java.util.HashMap<>();
            while (fa.find()) {
              String tbl = fa.group(2);
              String alias = fa.group(3);
              if (tbl != null) {
                // strip surrounding quotes
                if ((tbl.startsWith("\"") && tbl.endsWith("\"")) || (tbl.startsWith("'") && tbl.endsWith("'"))) {
                  tbl = tbl.substring(1, tbl.length() - 1);
                }
                found.add(tbl);
                if (alias != null && !alias.isEmpty()) {
                  aliasToTable.put(alias.toLowerCase(), tbl);
                }
              }
            }
            // resolve dotted identifiers like alias.col -> map alias to real table
            Pattern dotted = Pattern.compile("(?i)([A-Za-z_][A-Za-z0-9_]*)\\.([A-Za-z_][A-ZaZ0-9_]*)");
            Matcher dm = dotted.matcher(block);
            while (dm.find()) {
              String qualifier = dm.group(1);
              if (qualifier == null) continue;
              String q = qualifier.toLowerCase();
              if (aliasToTable.containsKey(q)) {
                found.add(aliasToTable.get(q));
              } else {
                // qualifier might itself be a table name
                found.add(qualifier);
              }
            }
          } catch (Exception rex) {
            log.debug("extractTablesFromEntityBody - fromAlias failed: {}", rex.getMessage());
          }
          log.debug("extractTablesFromEntityBody entity={} finalFound={}", entityName, found);
        }
      }
    } catch (Exception e) {
      log.debug("extractTablesFromEntityBody failed: {}", e.getMessage());
    }
    return found;
  }

  private Set<String> extractColumnsFromEntityBody(String fullSqlContent, String entityName, String keyword) {
    Set<String> found = new HashSet<>();
    if (fullSqlContent == null || entityName == null || entityName.isEmpty()) return found;
    try {
      Pattern p = Pattern.compile("(?is)create\\s+(or\\s+replace\\s+)?" + keyword + "\\b[\\s\\S]*end\\s*;");
      Matcher m = p.matcher(fullSqlContent);
      while (m.find()) {
        String block = m.group();
        if (!block.toUpperCase().contains(entityName.toUpperCase())) continue;
        // 1) SELECT ... INTO ... (capture select-list)
        Pattern selectInto = Pattern.compile("(?is)select\\s+([\\w\\.\\s,]+?)\\s+into\\b");
        Matcher si = selectInto.matcher(block);
        while (si.find()) {
          String list = si.group(1);
          String[] parts = list.split(",");
          for (String part : parts) {
            String token = part.trim();
            if (token.contains(".")) token = token.substring(token.indexOf('.') + 1);
            // strip function calls/aliases
            token = token.replaceAll("\\(.*\\)", "").replaceAll("\\s+as\\s+.*", "").trim();
            if (!token.isEmpty()) found.add(token);
          }
        }
        // 2) SELECT ... FROM ... (capture select-list before FROM)
        Pattern selectFrom = Pattern.compile("(?is)select\\s+([\\w\\.\\s,]+?)\\s+from\\b");
        Matcher sf = selectFrom.matcher(block);
        while (sf.find()) {
          String list = sf.group(1);
          String[] parts = list.split(",");
          for (String part : parts) {
            String token = part.trim();
            if (token.contains(".")) token = token.substring(token.indexOf('.') + 1);
            token = token.replaceAll("\\(.*\\)", "").replaceAll("\\s+as\\s+.*", "").trim();
            if (!token.isEmpty()) found.add(token);
          }
        }
        // 3) dotted identifier occurrences like table.col or alias.col
        Pattern dotted = Pattern.compile("(?i)([A-Za-z_][A-Za-z0-9_]*)\\.([A-Za-z_][A-Za-z0-9_]*)");
        Matcher dm = dotted.matcher(block);
        while (dm.find()) {
          String col = dm.group(2);
          if (col != null && !col.isEmpty()) found.add(col);
        }
        // 4) condition-style column occurrences in WHERE/ON clauses (e.g., pol_num = , col BETWEEN, col IN ( ) )
        try {
          Pattern cond = Pattern.compile("(?i)\\b([A-Za-z_][A-Za-z0-9_]*)\\b\\s*(?:=|<>|!=|<|>|<=|>=)");
          Matcher cm = cond.matcher(block);
          while (cm.find()) {
            String col = cm.group(1);
            if (col != null && !col.isEmpty()) found.add(col);
          }
          Pattern between = Pattern.compile("(?i)\\b([A-ZaZ_][A-ZaZ0-9_]*)\\b\\s+between\\b");
          Matcher bm = between.matcher(block);
          while (bm.find()) {
            String col = bm.group(1);
            if (col != null && !col.isEmpty()) found.add(col);
          }
          Pattern inPat = Pattern.compile("(?i)\\b([A-Za-z_][A-ZaZ0-9_]*)\\b\\s+in\\s*\\(");
          Matcher im = inPat.matcher(block);
          while (im.find()) {
            String col = im.group(1);
            if (col != null && !col.isEmpty()) found.add(col);
          }
        } catch (Exception rex) {
          log.debug("extractColumnsFromEntityBody - condition regex failed: {}", rex.getMessage());
        }
      }
    } catch (Exception e) {
      log.debug("extractColumnsFromEntityBody failed: {}", e.getMessage());
    }
    return found;
  }

  public List<SqlStatementInfo> parseAll(Path filePath, long fileSize) throws Exception {
    String sqlContent = FileUtility.readFile(filePath, fileSize);

    // Clean content of non-SQL directives first
//    String cleanedContent = cleanSqlContent(sqlContent);
    String cleanedContent = sqlContent;

    // Parse statements robustly (full parse or per-statement fallback)
    List<Statement> statementsList = parseStatementsRobust(cleanedContent);
    List<SqlStatementInfo> allStatements = new ArrayList<>();

    for (Statement stmt : statementsList) {
      Set<String> statementColumns = new HashSet<>();
      Set<String> statementReferencedColumns = new HashSet<>();
      Set<ReferencedObject> statementReferencedObjects = new HashSet<>();
      String entityType = null;
      String entityName = null;
      String operation = null;
      String schema = null;

      if (stmt instanceof Select select) {
        operation = "SELECT";
        // collect candidate schemas from the select parsing
        Set<String> candidateSchemas = new HashSet<>();
        extractFromSelect(select, statementReferencedObjects, statementColumns, statementReferencedColumns, candidateSchemas);
        // prefer a single schema if found
        if (!candidateSchemas.isEmpty()) schema = candidateSchemas.iterator().next();
      } else if (stmt instanceof CreateTable) {
        CreateTable createTable = (CreateTable) stmt;
        entityType = "TABLE";
        entityName = createTable.getTable().getName();
        // try to get schema from table object
        try {
          String s = createTable.getTable().getSchemaName();
          if (s != null && !s.isEmpty()) schema = s;
          else schema = extractSchemaFromQualifiedName(createTable.getTable().getName());
        } catch (Exception e) {
          // ignore and fallback
          schema = extractSchemaFromQualifiedName(createTable.getTable().getName());
        }
        operation = "CREATE_TABLE";
        createTable.getColumnDefinitions().forEach(columnDef -> {
          statementColumns.add(columnDef.getColumnName());
        });
      } else if (stmt instanceof CreateView) {
        CreateView createView = (CreateView) stmt;
        entityType = "VIEW";
        entityName = createView.getView().getName();
        try {
          String s = createView.getView().getSchemaName();
          if (s != null && !s.isEmpty()) schema = s;
          else schema = extractSchemaFromQualifiedName(createView.getView().getName());
        } catch (Exception e) {
          schema = extractSchemaFromQualifiedName(createView.getView().getName());
        }
        operation = "CREATE_VIEW";

        statementReferencedObjects.add(ReferencedObject.builder()
          .name(createView.getView().getName())
          .type("VIEW")
          .build());

        Select select = createView.getSelect();
        if (select != null) {
          Set<String> candidateSchemas = new HashSet<>();
          extractFromSelect(select, statementReferencedObjects, statementColumns, statementReferencedColumns, candidateSchemas);
          if (!candidateSchemas.isEmpty() && schema == null) schema = candidateSchemas.iterator().next();
        }
      } else if (stmt instanceof Insert) {
        Insert insert = (Insert) stmt;
        entityType = "TABLE";
        entityName = insert.getTable().getName();
        try {
          String s = insert.getTable().getSchemaName();
          if (s != null && !s.isEmpty()) schema = s;
          else schema = extractSchemaFromQualifiedName(insert.getTable().getName());
        } catch (Exception e) {
          schema = extractSchemaFromQualifiedName(insert.getTable().getName());
        }
        operation = "INSERT";
        if (insert.getColumns() != null) {
          insert.getColumns().forEach(column -> {
            statementColumns.add(column.getColumnName());
          });
        }
      } else if (stmt instanceof Update) {
        Update update = (Update) stmt;
        entityType = "TABLE";
        entityName = update.getTable().getName();
        try {
          String s = update.getTable().getSchemaName();
          if (s != null && !s.isEmpty()) schema = s;
          else schema = extractSchemaFromQualifiedName(update.getTable().getName());
        } catch (Exception e) {
          schema = extractSchemaFromQualifiedName(update.getTable().getName());
        }
        operation = "UPDATE";
        if (update.getColumns() != null) {
          update.getColumns().forEach(column -> {
            statementColumns.add(column.getColumnName());
          });
        }
      } else if (stmt instanceof Delete) {
        Delete delete = (Delete) stmt;
        entityType = "TABLE";
        entityName = delete.getTable().getName();
        try {
          String s = delete.getTable().getSchemaName();
          if (s != null && !s.isEmpty()) schema = s;
          else schema = extractSchemaFromQualifiedName(delete.getTable().getName());
        } catch (Exception e) {
          schema = extractSchemaFromQualifiedName(delete.getTable().getName());
        }
        operation = "DELETE";
      }
      // Handle CREATE FUNCTION statement
      else if (stmt.getClass().getSimpleName().equals("CreateFunctionalStatement")) {
        entityType = "FUNCTION";
        String stmtStr = stmt.toString();
        // locate the token 'FUNCTION' and take the next token as the function name to handle 'CREATE OR REPLACE FUNCTION' variants
        {
          String[] parts = stmtStr.split("\\s+");
          int funcIdx = -1;
          for (int i = 0; i < parts.length; i++) {
            if ("FUNCTION".equalsIgnoreCase(parts[i])) {
              funcIdx = i;
              break;
            }
          }
          if (funcIdx != -1 && funcIdx + 1 < parts.length) {
            String raw = parts[funcIdx + 1];
            String name = raw.split("\\(")[0].replaceAll("[,;]$", "");
            // remove possible schema qualifier (e.g., cas.GET_TCAMPAIGN_VALUES) leaving full name if present
            entityName = name;
            operation = "CREATE_FUNCTION";
          }
        }
        // Use TablesNamesFinder when possible
        Set<String> tablesInFunc = new HashSet<>();
        try {
          tablesInFunc.addAll(safeGetTables(stmt));
        } catch (Exception e) {
          log.debug("TablesNamesFinder failed for function/proc: {}. Falling back to regex", e.getMessage());
        }
        // If nothing found, attempt to extract from the full SQL content block for this entity
        // Also attempt to extract from the full SQL content block for this entity to capture body references
        try {
          tablesInFunc.addAll(extractTablesFromEntityBody(cleanedContent, entityName, "function"));
        } catch (Exception ex) {
          log.debug("extractTablesFromEntityBody failed for function: {}", ex.getMessage());
        }
        // Extract columns referenced in the function body for completeness
        try {
          statementReferencedColumns.addAll(extractColumnsFromEntityBody(cleanedContent, entityName, "function"));
        } catch (Exception ex) {
          log.debug("extractColumnsFromEntityBody (columns) failed for function: {}", ex.getMessage());
        }
        // DEBUG: show what we found for functions
        if (!tablesInFunc.isEmpty() || !statementReferencedColumns.isEmpty()) {
          log.debug("Function entity={} tablesInFunc={} columns={}", entityName, tablesInFunc, statementReferencedColumns);
        }
        for (String table : tablesInFunc) {
          statementReferencedObjects.add(ReferencedObject.builder().name(table).type("TABLE_OR_VIEW").build());
          String maybeSchema = extractSchemaFromQualifiedName(table);
          if (maybeSchema != null && schema == null) schema = maybeSchema;
        }
      }
      // Handle CREATE PROCEDURE statement
      else if (stmt.getClass().getSimpleName().equals("CreateProcedure") ||
        stmt.toString().toUpperCase().startsWith("CREATE PROCEDURE")) {
        entityType = "PROCEDURE";
        String stmtStr = stmt.toString();
        // locate the token 'PROCEDURE' and take the next token as the procedure name (handles 'CREATE OR REPLACE PROCEDURE')
        {
          String[] parts = stmtStr.split("\\s+");
          int procIdx = -1;
          for (int i = 0; i < parts.length; i++) {
            if ("PROCEDURE".equalsIgnoreCase(parts[i])) {
              procIdx = i;
              break;
            }
          }
          if (procIdx != -1 && procIdx + 1 < parts.length) {
            String raw = parts[procIdx + 1];
            String name = raw.split("\\(")[0].replaceAll("[,;]$", "");
            entityName = name;
            operation = "CREATE_PROCEDURE";
          }
        }
        Set<String> tablesInProc = new HashSet<>();
        try {
          tablesInProc.addAll(safeGetTables(stmt));
        } catch (Exception e) {
          log.debug("TablesNamesFinder failed for function/proc: {}.", e.getMessage());
        }
        if (tablesInProc.isEmpty()) {
          try {
            tablesInProc.addAll(extractTablesFromEntityBody(cleanedContent, entityName, "procedure"));
          } catch (Exception ex) {
            log.debug("extractTablesFromEntityBody failed for procedure: {}", ex.getMessage());
          }
        }
        // Fallback: also scan entire cleaned content for table references (helps capture tables that the parser missed)
        try {
          tablesInProc.addAll(extractTablesByRegex(cleanedContent));
        } catch (Exception ex) {
          log.debug("extractTablesByRegex failed over full content for procedure: {}", ex.getMessage());
        }
        // Extract columns referenced in the procedure body for completeness
        try {
          statementReferencedColumns.addAll(extractColumnsFromEntityBody(cleanedContent, entityName, "procedure"));
        } catch (Exception ex) {
          log.debug("extractColumnsFromEntityBody (columns) failed for procedure: {}", ex.getMessage());
        }
        // DEBUG: show what we found for procedures
        if (!tablesInProc.isEmpty() || !statementReferencedColumns.isEmpty()) {
          log.debug("Procedure entity={} tablesInProc={} columns={}", entityName, tablesInProc, statementReferencedColumns);
        }
        for (String table : tablesInProc) {
          statementReferencedObjects.add(ReferencedObject.builder().name(table).type("TABLE_OR_VIEW").build());
          String maybeSchema = extractSchemaFromQualifiedName(table);
          if (maybeSchema != null && schema == null) schema = maybeSchema;
        }
      }
      // Handle CREATE TRIGGER statement
      else if (stmt.getClass().getSimpleName().equals("CreateTrigger") ||
        stmt.toString().toUpperCase().startsWith("CREATE TRIGGER")) {
        entityType = "TRIGGER";
        String stmtStr = stmt.toString();
        // locate TRIGGER token and extract following token as name
        {
          String[] parts = stmtStr.split("\\s+");
          int trigIdx = -1;
          for (int i = 0; i < parts.length; i++) {
            if ("TRIGGER".equalsIgnoreCase(parts[i])) {
              trigIdx = i;
              break;
            }
          }
          if (trigIdx != -1 && trigIdx + 1 < parts.length) {
            entityName = parts[trigIdx + 1].replaceAll("[,;]$", "");
            operation = "CREATE_TRIGGER";
          }
        }
        Set<String> tablesInTrigger = new HashSet<>();
        try {
          tablesInTrigger.addAll(safeGetTables(stmt));
        } catch (Exception e) {
          log.debug("TablesNamesFinder failed for trigger: {}.", e.getMessage());
        }
        if (tablesInTrigger.isEmpty()) {
          try {
            tablesInTrigger.addAll(extractTablesFromEntityBody(cleanedContent, entityName, "trigger"));
          } catch (Exception ex) {
            log.debug("extractTablesFromEntityBody failed for trigger: {}", ex.getMessage());
          }
        }
        // Extract columns referenced in the trigger body for completeness
        try {
          statementReferencedColumns.addAll(extractColumnsFromEntityBody(cleanedContent, entityName, "trigger"));
        } catch (Exception ex) {
          log.debug("extractColumnsFromEntityBody (columns) failed for trigger: {}", ex.getMessage());
        }
        // DEBUG: show what we found for triggers
        if (!tablesInTrigger.isEmpty() || !statementReferencedColumns.isEmpty()) {
          log.debug("Trigger entity={} tablesInTrigger={} columns={}", entityName, tablesInTrigger, statementReferencedColumns);
        }
        for (String table : tablesInTrigger) {
          statementReferencedObjects.add(ReferencedObject.builder().name(table).type("TABLE_OR_VIEW").build());
          String maybeSchema = extractSchemaFromQualifiedName(table);
          if (maybeSchema != null && schema == null) schema = maybeSchema;
        }
      }

      // Add columns from referenced columns to ensure completeness
      statementColumns.addAll(statementReferencedColumns);

      // Create SqlStatementInfo for this statement with its own independent dependencies
      SqlStatementInfo statementInfo = SqlStatementInfo.builder()
        .entityType(entityType)
        .entityName(entityName)
        .operation(operation)
        .schema(schema)
        .columns(new HashSet<>(statementColumns))
        .referencedColumns(new HashSet<>(statementReferencedColumns))
        .sqlText(stmt.toString())
        .referencedObjects(new HashSet<>(statementReferencedObjects))
        .build();

      allStatements.add(statementInfo);
    }

    return allStatements;
  }
}
