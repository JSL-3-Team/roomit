-- KEYS: cooldown, hourly-count
-- ARGV: cooldown TTL, hourly limit, hourly TTL
if redis.call('EXISTS', KEYS[1]) == 1 then
    return 0
end

if tonumber(redis.call('GET', KEYS[2]) or '0') >= tonumber(ARGV[2]) then
    return 0
end

local count = redis.call('INCR', KEYS[2])
if count == 1 then
    redis.call('EXPIRE', KEYS[2], ARGV[3])
end
redis.call('SET', KEYS[1], '1', 'EX', ARGV[1])
return 1
