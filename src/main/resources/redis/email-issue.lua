-- KEYS: code, attempts, cooldown, hourly-count, verified
-- ARGV: code hash, code TTL, cooldown TTL, hourly limit, hourly TTL
if redis.call('EXISTS', KEYS[3]) == 1 then
    return 0
end
if tonumber(redis.call('GET', KEYS[4]) or '0') >= tonumber(ARGV[4]) then
    return 0
end
local count = redis.call('INCR', KEYS[4])
if count == 1 then
    redis.call('EXPIRE', KEYS[4], ARGV[5])
end
redis.call('SET', KEYS[3], '1', 'EX', ARGV[3])
redis.call('SET', KEYS[1], ARGV[1], 'EX', ARGV[2])
redis.call('SET', KEYS[2], '0', 'EX', ARGV[2])
redis.call('DEL', KEYS[5])
return 1
