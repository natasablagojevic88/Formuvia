SELECT p.proname                                AS name,
       CASE p.prokind WHEN 'p' THEN 'PROCEDURE'
                      ELSE 'FUNCTION' END       AS type,
       pg_get_functiondef(p.oid)                AS definition
FROM pg_proc p
JOIN pg_namespace n ON n.oid = p.pronamespace
WHERE n.nspname = current_schema()
  AND p.prokind <> 'a'
  AND p.proname NOT IN ('table_listen', 'create_audit', 'table_listen_notification')
  AND NOT EXISTS (SELECT 1
                  FROM pg_depend d
                  WHERE d.classid = 'pg_proc'::regclass
                    AND d.objid = p.oid
                    AND d.deptype = 'e')