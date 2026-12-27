delete
from 
token
where 
now() > coalesce(refresh_token_exipires, access_token_exipires)
or active is false