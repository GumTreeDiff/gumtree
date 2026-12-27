largest <- function(x, na.rm = TRUE) {
  if (length(x) == 0) return(NULL)
  max(x, na.rm = na.rm)
}
