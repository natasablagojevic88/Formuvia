select 
distinct
i.id,
bi."name",
i.enter_time,
(CASE WHEN i.task_user IS NULL then FALSE ELSE TRUE end ),
g.name
from 
bpm_process_execute_item i
left join bpm_group g on g.id=i.task_group 
left join bpm_group_user gu on g.id=gu.user_group 
,
bpm_item bi
where 
i.status ='ACTIVE'
and i.bpm_item =bi.id
and (i.task_user = ? OR ( i.task_user IS NULL and gu.appuser=?))
order by 
3 DESC
LIMIT ?