-- KEYS: code, attempts, verified
-- ARGV: submitted code hash, max attempts, token hash, token TTL
local expected = redis.call('GET', KEYS[1])
if not expected then
    return 0
end
local attempts = tonumber(redis.call('GET', KEYS[2]) or '0')
if attempts >= tonumber(ARGV[2]) then
    return -2
end
if expected ~= ARGV[1] then
    local count = redis.call('INCR', KEYS[2])
    if count == 1 then
        redis.call('PEXPIRE', KEYS[2], redis.call('PTTL', KEYS[1]))
    end
    if count >= tonumber(ARGV[2]) then
        return -2
    end
    return -1
end
redis.call('DEL', KEYS[1], KEYS[2])
redis.call('SET', KEYS[3], ARGV[3], 'EX', ARGV[4])
return 1
