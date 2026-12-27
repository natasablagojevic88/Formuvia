select exists (select 1 from bpm_process_execute e
join bpm_model m on m.id = e.model
where e.active and m.model = ? and e.data_id = ANY(?))