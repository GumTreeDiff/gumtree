module Sample where

data Shape = Square Double | Empty deriving Show

area :: Shape -> Double
area (Square s) = s * s
area Empty = 0
