if redis.call('EXISTS', KEYS[1]) == 1 then
    return 0
end

redis.call('HSET', KEYS[1], 'memberId', ARGV[1], 'current', ARGV[2], 'tokenVersion', ARGV[3], 'usedExpiryApplied', '1')
redis.call('EXPIRE', KEYS[1], ARGV[4])
return 1
