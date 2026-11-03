CREATE TABLE datafirewall.cache_version (
	cache_name varchar(50) NOT NULL,
	"version" int4 NOT NULL,
	created_at timestamp NULL DEFAULT now(),
	CONSTRAINT cache_version_pk PRIMARY KEY (cache_name, version)
);