select 
t.data_id,
m.id,
m."name",
t."action",
t.date_time 
from track t,
model m
where 
m.code =t.table_name 
and t.app_user =?
order by t.id desc
limit ?